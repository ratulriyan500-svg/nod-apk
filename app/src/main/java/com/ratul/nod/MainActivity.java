package com.ratul.nod;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {

    private static final String NOD_URL =
            "https://friendly-cod-vpg5vj5v497v35q5-4311.app.github.dev/";
    private static final String AGENT_SWITCH_URL =
            "https://ratulriyan500-svg.github.io/agent-switch/";

    // How long the app may stay in the background before returning
    // triggers a fresh load of the start URL (v1.1 black-screen fix).
    private static final long BACKGROUND_RELOAD_THRESHOLD_MS = 20_000;
    // If a page starts but its progress never completes, it is
    // treated as blank and reloaded once.
    private static final long BLANK_PAGE_TIMEOUT_MS = 20_000;

    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;

    private long backgroundedAtMs = 0;
    private boolean blankReloadDone = false;
    private boolean showingWakePage = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final Runnable blankPageCheck = new Runnable() {
        @Override
        public void run() {
            if (webView == null || showingWakePage || blankReloadDone) {
                return;
            }
            if (webView.getProgress() < 100) {
                // Content appears blank: the URL loaded but progress
                // never completed. Reload once.
                blankReloadDone = true;
                reloadNod();
            }
        }
    };

    private void scheduleBlankPageCheck(long delayMs) {
        mainHandler.removeCallbacks(blankPageCheck);
        mainHandler.postDelayed(blankPageCheck, delayMs);
    }

    private void reloadNod() {
        if (webView == null) {
            return;
        }
        showingWakePage = false;
        webView.loadUrl(NOD_URL);
    }

    private void showWakePage() {
        if (webView == null || showingWakePage) {
            return;
        }
        showingWakePage = true;
        mainHandler.removeCallbacks(blankPageCheck);
        String html = "<!DOCTYPE html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1'>"
                + "<style>"
                + "body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;"
                + "background:#0b0f14;color:#e6edf3;font-family:system-ui,-apple-system,'Segoe UI',Roboto,sans-serif;"
                + "text-align:center;padding:24px;box-sizing:border-box}"
                + ".card{max-width:420px}"
                + ".logo{font-size:28px;font-weight:800;letter-spacing:.35em;color:#2f81f7}"
                + "h1{font-size:28px;margin:12px 0}"
                + "p{color:#9aa7b4;line-height:1.6;margin:0 0 24px}"
                + "a{display:block;text-decoration:none;font-weight:700;letter-spacing:.08em;"
                + "padding:14px 20px;border-radius:12px;margin:10px 0}"
                + ".primary{background:#2f81f7;color:#fff}"
                + ".secondary{border:1px solid #30363d;color:#e6edf3;background:#161b22}"
                + "</style></head><body><div class='card'>"
                + "<div class='logo'>NOD</div>"
                + "<h1>Nod may be asleep</h1>"
                + "<p>Nod did not wake up in time. Your session is saved, so try again "
                + "to reload Nod, or open Agent Switch while it wakes up.</p>"
                + "<a class='primary' href='" + NOD_URL + "'>TRY AGAIN</a>"
                + "<a class='secondary' href='" + AGENT_SWITCH_URL + "'>OPEN AGENT SWITCH</a>"
                + "</div></body></html>";
        webView.loadDataWithBaseURL(NOD_URL, html, "text/html", "UTF-8", null);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(false);
        s.setSupportZoom(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    if (url.contains("app.github.dev") || url.contains("github.com")) {
                        return false; // stay inside the app
                    }
                }
                // Everything else (wa.me, tel:, mailto:, other sites) opens in its own app/browser
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {}
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (!showingWakePage) {
                    scheduleBlankPageCheck(BLANK_PAGE_TIMEOUT_MS);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                // Main frame only: subresource failures must not show the wake page.
                if (request != null && request.isForMainFrame() && !showingWakePage) {
                    showWakePage();
                }
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (failingUrl != null && failingUrl.startsWith(NOD_URL) && !showingWakePage) {
                    showWakePage();
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
                if (request != null && request.isForMainFrame()
                        && errorResponse != null && errorResponse.getStatusCode() >= 500
                        && !showingWakePage) {
                    showWakePage();
                }
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                fileCallback = callback;
                Intent intent = params.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= 100) {
                    blankReloadDone = false;
                    mainHandler.removeCallbacks(blankPageCheck);
                }
            }
        });
        if (savedInstanceState == null) {
            webView.loadUrl(NOD_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        backgroundedAtMs = System.currentTimeMillis();
        if (webView != null) {
            webView.onPause();
            webView.pauseTimers();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView == null) {
            return;
        }
        webView.onResume();
        webView.resumeTimers();
        if (backgroundedAtMs > 0) {
            long awayMs = System.currentTimeMillis() - backgroundedAtMs;
            backgroundedAtMs = 0;
            if (awayMs > BACKGROUND_RELOAD_THRESHOLD_MS) {
                // Was in the background long enough for the WebView
                // renderer to go stale / black: reload once. The Nod
                // session persists (auth token is kept by the page),
                // so this lands back inside, signed in.
                blankReloadDone = false;
                reloadNod();
                return;
            }
        }
        // Returned quickly, but the page never finished loading:
        // give it a little longer, then reload once if still blank.
        if (!showingWakePage && webView.getUrl() != null
                && webView.getProgress() < 100 && !blankReloadDone) {
            scheduleBlankPageCheck(10_000);
        }
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(blankPageCheck);
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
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
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && fileCallback != null) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                results = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(results);
            fileCallback = null;
        }
    }
}
