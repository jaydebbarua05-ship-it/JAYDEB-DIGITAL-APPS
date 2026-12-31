
package com.jaydeb.digitalapp

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.os.Bundle
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.net.toUri

class MainActivity : ComponentActivity() {

    private lateinit var webView: WebView

    companion object {
        private const val WEBSITE_HOST =
            "jaydebbarua05-ship-it.github.io"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        // WebView settings
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            cacheMode = WebSettings.LOAD_DEFAULT
        }

        // Cookie support
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance()
            .setAcceptThirdPartyCookies(webView, false)

        // Website security
        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url

                return uri.scheme != "https" ||
                        uri.host != WEBSITE_HOST
            }
        }

        webView.webChromeClient = WebChromeClient()

        // JavaScript download bridge
        webView.addJavascriptInterface(
            AndroidDownloader(),
            "AndroidDownloader"
        )

        // Download listener
        webView.setDownloadListener {
                url, userAgent, contentDisposition, mimeType, _ ->

            val fileName = URLUtil.guessFileName(
                url,
                contentDisposition,
                mimeType
            )

            val isApk = isApkFile(
                url,
                fileName,
                contentDisposition,
                mimeType
            )

            downloadFile(
                url,
                fileName,
                userAgent,
                isApk
            )
        }

        // Open JAYDEB DIGITAL APPS
        webView.loadUrl(
            "https://jaydebbarua05-ship-it.github.io/JAYDEB-DIGITAL-APPS/"
        )

        // Back button
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {

                override fun handleOnBackPressed() {
                    if (webView.canGoBack()) {
                        webView.goBack()
                    } else {
                        finish()
                    }
                }
            }
        )
    }

    // JavaScript interface
    inner class AndroidDownloader {

        @Suppress("unused")
        @JavascriptInterface
        fun downloadApk(
            downloadUrl: String,
            fileName: String
        ) {
            runOnUiThread {
                downloadFile(
                    downloadUrl,
                    fileName,
                    webView.settings.userAgentString,
                    true
                )
            }
        }
    }

    // Detect APK files
    private fun isApkFile(
        url: String,
        fileName: String,
        contentDisposition: String?,
        mimeType: String?
    ): Boolean {

        return url.substringBefore("?").let {
            it.endsWith(".apk", true) ||
                    it.endsWith(".bin", true)
        } ||
                fileName.endsWith(".apk", true) ||
                fileName.endsWith(".bin", true) ||
                contentDisposition?.contains(".apk", true) == true ||
                contentDisposition?.contains(".bin", true) == true ||
                mimeType.equals(
                    "application/vnd.android.package-archive",
                    ignoreCase = true
                )
    }

    // Check allowed download URL
    private fun isAllowedDownloadUrl(url: String): Boolean {

        return try {
            val uri = url.toUri()
            val host = uri.host ?: return false

            uri.scheme == "https" &&
                    (
                            host == "github.com" ||
                                    host == "raw.githubusercontent.com" ||
                                    host == "api.github.com" ||
                                    host.endsWith(".githubusercontent.com")
                            )

        } catch (_: Exception) {
            false
        }
    }

    // Download file
    private fun downloadFile(
        downloadUrl: String,
        originalName: String,
        userAgent: String,
        isApk: Boolean
    ) {

        try {

            if (!isAllowedDownloadUrl(downloadUrl)) {
                Toast.makeText(
                    this,
                    "Invalid or unsupported download URL",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            val downloadManager = getSystemService(
                DOWNLOAD_SERVICE
            ) as DownloadManager

            // Clean filename
            var fileName = originalName
                .substringAfterLast("/")
                .substringBefore("?")
                .trim()
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")

            if (fileName.isBlank()) {
                fileName = "download"
            }

            // Force APK extension for APK downloads
            if (isApk) {
                fileName = fileName
                    .substringBeforeLast(".")
                    .removeSuffix(".")
                    .ifBlank { "download" } + ".apk"
            }

            // Detect MIME type
            val extension = fileName
                .substringAfterLast(".", "")
                .lowercase()

            val finalMimeType = if (isApk) {
                "application/vnd.android.package-archive"
            } else {
                MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(extension)
                    ?: "application/octet-stream"
            }

            val request = DownloadManager.Request(
                downloadUrl.toUri()
            )

            request.setTitle(fileName)
            request.setDescription("Downloading file...")
            request.setMimeType(finalMimeType)

            if (userAgent.isNotBlank()) {
                request.addRequestHeader(
                    "User-Agent",
                    userAgent
                )
            }

            // Cookie support
            val cookies = CookieManager.getInstance()
                .getCookie(downloadUrl)

            if (!cookies.isNullOrBlank()) {
                request.addRequestHeader("Cookie", cookies)
            }

            request.setNotificationVisibility(
                DownloadManager.Request
                    .VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )

            request.setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                fileName
            )

            downloadManager.enqueue(request)

            Toast.makeText(
                this,
                "Download started: $fileName",
                Toast.LENGTH_LONG
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Download error: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Destroy WebView
    override fun onDestroy() {
        webView.stopLoading()
        webView.removeJavascriptInterface("AndroidDownloader")
        webView.destroy()
        super.onDestroy()
    }
}
