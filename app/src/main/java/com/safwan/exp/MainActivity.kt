package com.safwan.exp

import android.annotation.SuppressLint
import android.database.Cursor
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Safwan Exp — Single-activity Android WebView host (Kotlin, minSdk 24, targetSdk 37).
 *
 * Architecture & Invariants:
 * - 100% offline, zero runtime permissions (not even INTERNET).
 * - Hosts the single-file SPA `file:///android_asset/index.html` (mirrored to `docs/index.html`
 *   for the GitHub Pages PWA). See `AGENTS.md` for mirroring, signing, and release rules.
 * - Exposes `window.AndroidBridge` (`saveFile`, `openFilePicker`, `setStatusBarStyle`, `setBackIntercept`) for
 *   zero-permission SAF JSON backup/restore, dynamic light/dark system bar tinting, and predictive back.
 *
 * FIX NOTE (Backup bug):
 * Backups used to be written straight to the public Downloads folder via
 * MediaStore, with no picker shown to the user — so "Backup" would report
 * success without the person ever choosing where the file went. Restore,
 * meanwhile, already opened a proper system file picker so the user could
 * pick any location (file manager, Drive, etc).
 *
 * Backup now uses ACTION_CREATE_DOCUMENT (the Storage Access Framework),
 * which opens that same kind of picker and lets the user choose exactly
 * where to save the backup — Downloads, a Drive-backed folder, an SD
 * card, wherever they have access to. This requires no storage permission
 * on any supported Android version, so the legacy MediaStore/permission
 * path has been removed entirely.
 *
 * FIX NOTE (Restore bug, kept from before):
 * The file picker for restore uses a permissive wildcard MIME type
 * (asterisk, slash, asterisk) rather than "application/json", because
 * many file managers/providers mis-tag .json files as "text/plain" or
 * "application/octet-stream" - a strict MIME filter made valid backup
 * files show up greyed out / unselectable. The .json extension is still
 * verified in Kotlin before handing the file back to the WebView.
 *
 * FIX NOTE (First-install zoomed-in bug):
 * On a completely fresh install, Android's WebView has no per-app
 * "app_webview" data directory yet. The very first time a WebView is
 * created in that state, Chromium computes its initial page scale
 * before it has settled on the real device density/viewport metrics,
 * so the page briefly renders zoomed in - purely a first-run cold-start
 * quirk. Once the WebView data directory exists (which happens the
 * moment the WebView is created), every later launch uses the correct
 * scale immediately - matching exactly what was seen: broken only on
 * first install, fine forever after leaving and reopening.
 *
 * `useWideViewPort` + `loadWithOverviewMode` force WebView to size the
 * page against the actual device width and honor the page's own
 * "width=device-width" viewport meta tag instead of trusting its own
 * not-yet-settled first-run calculation. `textZoom = 100` additionally
 * stops the OS "font size" accessibility setting from independently
 * scaling WebView text on top of the page's own CSS. Together these
 * make first launch match every later launch.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var webView: WebView
    private lateinit var backCallback: OnBackPressedCallback
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    companion object {
        private const val COLOR_BG_DARK = 0xFF0A0B0D.toInt()
        private const val COLOR_BG_LIGHT = 0xFFF7F6F1.toInt()
        private const val MAX_RESTORE_BYTES = 5 * 1024 * 1024
    }

    private class FileTooLargeException : IOException("Backup file exceeds 5 MB limit")

    /** Bytes queued for the next successful ACTION_CREATE_DOCUMENT result (UI thread only). */
    private var pendingBackupBytes: ByteArray? = null

    /** Prevents overlapping SAF pickers and clobbering pendingBackupBytes (UI thread only). */
    private var pickerInFlight: Boolean = false

    private val filePickerLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            handlePickedFile(uri)
        }

    private val createBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
            handleBackupDestination(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(COLOR_BG_DARK)
        }
        webView = WebView(this).apply {
            setBackgroundColor(COLOR_BG_DARK)
            overScrollMode = WebView.OVER_SCROLL_NEVER
        }
        rootContainer.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(rootContainer)

        // Keep web content clear of the status bar, display cutout, navigation bar and IME keyboard
        // across Android 7 (API 24) through Android 17 (API 37). Consuming insets also ensures CSS
        // env(safe-area-inset-*) resolves to 0 so there is never double padding.
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { v, insets ->
            val i = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            v.setPadding(i.left, i.top, i.right, i.bottom)
            WindowInsetsCompat.CONSUMED
        }

        // Disabled by default so Android 17 (API 37) predictive back works natively on the root page.
        // JS toggles this via AndroidBridge.setBackIntercept(true) when a modal, menu, or sub-page is open.
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                if (isFinishing || isDestroyed) return
                webView.evaluateJavascript("window.onAndroidBack && window.onAndroidBack();", null)
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback)

        setupWebView()
        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        ioExecutor.shutdownNow()
        pendingBackupBytes = null
        pickerInFlight = false
        webView.removeJavascriptInterface("AndroidBridge")
        webView.stopLoading()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true          // required: app uses localStorage
            allowFileAccess = true
            allowContentAccess = true
            cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            // See FIX NOTE (First-install zoomed-in bug) above the class.
            useWideViewPort = true
            loadWithOverviewMode = true
            textZoom = 100
        }
        // Extra safety net for the same first-install zoom bug: forcing a
        // scale recalculation once the page has actually finished loading
        // guarantees a correct render even on devices/OEM WebView builds
        // where the settings above alone aren't enough on that first run.
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                // Keep everything inside the WebView; it's a single local page app.
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.setInitialScale(0)
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
    }

    // ─────────────────────────────────────────────
    // JS <-> Native bridge
    // ─────────────────────────────────────────────
    inner class AndroidBridge {

        @JavascriptInterface
        fun saveFile(base64Data: String, filename: String) {
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (pickerInFlight) {
                    notifySaveResult("error", "Another file operation is already in progress")
                    return@runOnUiThread
                }
                pickerInFlight = true
                ioExecutor.execute {
                    try {
                        // Decode off the main thread, then launch SAF picker on UI thread.
                        val decoded = Base64.decode(base64Data, Base64.DEFAULT)
                        runOnUiThread {
                            if (isFinishing || isDestroyed) {
                                pickerInFlight = false
                                return@runOnUiThread
                            }
                            try {
                                pendingBackupBytes = decoded
                                createBackupLauncher.launch(filename)
                            } catch (e: Exception) {
                                Log.e("AndroidBridge", "createBackupLauncher failed", e)
                                pendingBackupBytes = null
                                pickerInFlight = false
                                notifySaveResult("error", e.message ?: "Unknown error")
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("AndroidBridge", "saveFile decode failed", e)
                        runOnUiThread {
                            pendingBackupBytes = null
                            pickerInFlight = false
                            notifySaveResult("error", e.message ?: "Unknown error")
                        }
                    }
                }
            }
        }

        @JavascriptInterface
        fun openFilePicker() {
            runOnUiThread {
                if (isFinishing || isDestroyed || pickerInFlight) return@runOnUiThread
                pickerInFlight = true
                try {
                    // "*/*" is intentional -> see FIX NOTE above the class.
                    filePickerLauncher.launch("*/*")
                } catch (e: Exception) {
                    pickerInFlight = false
                    Log.e("AndroidBridge", "openFilePicker failed", e)
                    Toast.makeText(this@MainActivity, "Could not open file picker", Toast.LENGTH_SHORT).show()
                }
            }
        }

        @JavascriptInterface
        fun setStatusBarStyle(isDark: Boolean) {
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val bgColor = if (isDark) COLOR_BG_DARK else COLOR_BG_LIGHT
                rootContainer.setBackgroundColor(bgColor)
                webView.setBackgroundColor(bgColor)
                val insetsController = WindowCompat.getInsetsController(window, webView)
                // Light system bar icons look correct on a dark app background, and vice versa.
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
            }
        }

        @JavascriptInterface
        fun setBackIntercept(enabled: Boolean) {
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                backCallback.isEnabled = enabled
            }
        }
    }

    private fun notifySaveResult(status: String, msg: String) {
        if (isFinishing || isDestroyed) return
        val quotedStatus = JSONObject.quote(status)
        val quotedMsg = JSONObject.quote(msg)
        val js = "window.onAndroidSaveResult && window.onAndroidSaveResult($quotedStatus, $quotedMsg);"
        webView.evaluateJavascript(js, null)
    }

    // ─────────────────────────────────────────────
    // Saving backups (user picks the destination via SAF)
    // ─────────────────────────────────────────────
    private fun handleBackupDestination(uri: Uri?) {
        val bytes = pendingBackupBytes
        pendingBackupBytes = null

        if (uri == null) {
            pickerInFlight = false
            // User backed out of the picker without choosing a location.
            notifySaveResult("cancelled", "")
            return
        }
        if (bytes == null) {
            pickerInFlight = false
            notifySaveResult("error", "Backup data was lost, please try again")
            return
        }
        ioExecutor.execute {
            try {
                contentResolver.openOutputStream(uri)?.use { out -> out.write(bytes) }
                    ?: throw IOException("Could not open output stream")
                runOnUiThread {
                    pickerInFlight = false
                    notifySaveResult("ok", "")
                }
            } catch (e: Exception) {
                Log.e("AndroidBridge", "handleBackupDestination failed", e)
                runOnUiThread {
                    pickerInFlight = false
                    notifySaveResult("error", e.message ?: "Unknown error")
                }
            }
        }
    }

    // ─────────────────────────────────────────────
    // Restoring backups (user picks the source via SAF)
    // ─────────────────────────────────────────────
    private fun handlePickedFile(uri: Uri?) {
        if (uri == null) {
            pickerInFlight = false
            return // user cancelled picker
        }
        ioExecutor.execute {
            try {
                val name = (queryDisplayName(uri) ?: uri.lastPathSegment ?: "").trim()
                val hasJsonExt = name.lowercase(Locale.ROOT).endsWith(".json")
                val baseName = name.substringAfterLast('/')
                val missingExt = !baseName.contains('.')
                val mimeType = try { contentResolver.getType(uri) } catch (_: Exception) { null }
                val isJsonMime = missingExt && mimeType.equals("application/json", ignoreCase = true)
                if (!hasJsonExt && !isJsonMime) {
                    runOnUiThread {
                        pickerInFlight = false
                        if (!isFinishing && !isDestroyed) {
                            Toast.makeText(this, "Only .json backup files can be restored", Toast.LENGTH_SHORT).show()
                        }
                    }
                    return@execute
                }
                val bytes = readBytes(uri)
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val js = "window.onAndroidFileContent && window.onAndroidFileContent(${JSONObject.quote(base64)});"
                runOnUiThread {
                    pickerInFlight = false
                    if (!isFinishing && !isDestroyed) {
                        webView.evaluateJavascript(js, null)
                    }
                }
            } catch (e: FileTooLargeException) {
                Log.w("AndroidBridge", "handlePickedFile rejected oversized file", e)
                runOnUiThread {
                    pickerInFlight = false
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Backup file is too large (max 5 MB)", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("AndroidBridge", "handlePickedFile failed", e)
                runOnUiThread {
                    pickerInFlight = false
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Could not read the selected file", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(uri, null, null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        } finally {
            cursor?.close()
        }
        return null
    }

    private fun readBytes(uri: Uri): ByteArray {
        val input = contentResolver.openInputStream(uri) ?: throw IOException("Cannot open file")
        val out = ByteArrayOutputStream()
        input.use { stream ->
            val buffer = ByteArray(8192)
            var totalRead = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                totalRead += read
                if (totalRead > MAX_RESTORE_BYTES) {
                    throw FileTooLargeException()
                }
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    }
}
