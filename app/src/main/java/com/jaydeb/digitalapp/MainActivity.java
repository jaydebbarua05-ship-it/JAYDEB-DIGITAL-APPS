package com.jaydeb.digitalapp;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.net.URLDecoder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    private WebView webView;

    private static final String WEBSITE_URL =
            "https://jaydebbarua05-ship-it.github.io/JAYDEB-DIGITAL-APPS/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);

        CookieManager.getInstance().setAcceptCookie(true);

        webView.addJavascriptInterface(
                new AndroidDownloader(),
                "AndroidDownloader"
        );

        webView.setWebViewClient(new WebViewClient());

        webView.setWebChromeClient(new WebChromeClient());

        webView.setDownloadListener((url, userAgent,
                contentDisposition, mimeType, contentLength) -> {

            downloadApk(url, getFileName(
                    url, contentDisposition, mimeType
            ));
        });

        webView.loadUrl(WEBSITE_URL);
    }

    private class AndroidDownloader {

        @JavascriptInterface
        public void downloadApk(String url, String fileName) {
            runOnUiThread(() -> downloadFile(url, fileName));
        }
    }

    private void downloadFile(String url, String fileName) {

        try {
            if (url == null || !url.startsWith("https://")) {
                showToast("Invalid download link");
                return;
            }

            Uri uri = Uri.parse(url);
            String host = uri.getHost();

            boolean trusted =
                    host != null &&
                    (host.equals("raw.githubusercontent.com") ||
                     host.equals("github.com") ||
                     host.equals("jaydebbarua05-ship-it.github.io") ||
                     host.endsWith(".githubusercontent.com"));

            if (!trusted) {
                showToast("Untrusted download link");
                return;
            }

            String name = normalizeApkName(fileName);

            DownloadManager manager = (DownloadManager)
                    getSystemService(Context.DOWNLOAD_SERVICE);

            if (manager == null) {
                showToast("Download service unavailable");
                return;
            }

            DownloadManager.Request request =
                    new DownloadManager.Request(uri);

            request.setTitle(name);
            request.setDescription("Downloading APK...");
            request.setMimeType(
                    "application/vnd.android.package-archive"
            );

            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            );

            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) {
                request.addRequestHeader("Cookie", cookie);
            }

            request.setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    name
            );

            manager.enqueue(request);

            showToast("APK download started: " + name);

        } catch (Exception e) {
            showToast("Download failed: " + e.getMessage());
        }
    }

    private String normalizeApkName(String name) {

        if (name == null || name.trim().isEmpty()) {
            name = "download.apk";
        }

        try {
            name = URLDecoder.decode(name.trim(), "UTF-8");
        } catch (Exception ignored) { }

        name = name.substring(name.lastIndexOf("/") + 1);
        name = name.replaceAll("[\\\\/:*?\"<>|]", "_");

        String lower = name.toLowerCase();

        if (lower.endsWith(".apk.bin")) {
            name = name.substring(0, name.length() - 4);
        } else if (lower.endsWith(".bin")) {
            name = name.substring(0, name.length() - 4) + ".apk";
        } else if (!lower.endsWith(".apk")) {
            name += ".apk";
        }

        return name;
    }

    private String getFileName(
            String url,
            String contentDisposition,
            String mimeType) {

        String name = null;

        if (contentDisposition != null) {
            Matcher matcher = Pattern.compile(
                    "(?i)filename\\*=UTF-8''([^;]+)"
            ).matcher(contentDisposition);

            if (matcher.find()) {
                name = matcher.group(1);
            }

            if (name == null) {
                matcher = Pattern.compile(
                        "(?i)filename\\s*=\\s*\"?([^;\\\"]+)"
                ).matcher(contentDisposition);

                if (matcher.find()) {
                    name = matcher.group(1).trim();
                }
            }
        }

        if (name == null || name.trim().isEmpty()) {
            name = Uri.parse(url).getLastPathSegment();
        }

        if (name == null || name.trim().isEmpty()) {
            name = "download.apk";
        }

        return normalizeApkName(name);
    }

    private void showToast(String message) {
        runOnUiThread(() ->
                Toast.makeText(
                        MainActivity.this,
                        message,
                        Toast.LENGTH_LONG
                ).show()
        );
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidDownloader");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
