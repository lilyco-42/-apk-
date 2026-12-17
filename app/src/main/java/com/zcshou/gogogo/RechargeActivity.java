package com.acooldog.toolbox;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.acooldog.toolbox.config.WebPointsManager;

/**
 * 充值页：内嵌站点商城，自动带登录态，不用跳浏览器。
 *
 * 站点的充值/商城页面靠 Bearer token 调接口，token 存在 localStorage，
 * 所以进页面先注入 token，页面自己就能识别当前账号。
 */
public class RechargeActivity extends BaseActivity {

    private WebView webView;
    private ProgressBar progress;

    /** 直接落到商城充值页。 */
    private static final String URL_TOPUP = WebPointsManager.SITE_BUY;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_recharge);

        webView = findViewById(R.id.recharge_web);
        progress = findViewById(R.id.recharge_progress);
        TextView title = findViewById(R.id.recharge_title);
        if (title != null) {
            title.setText("充值积分");
        }
        TextView close = findViewById(R.id.recharge_close);
        if (close != null) {
            close.setOnClickListener(v -> finish());
        }

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setUserAgentString(s.getUserAgentString() + " PaoDouApp/2.5.3");

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            private boolean sessionApplied;
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return navigate(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return url == null || navigate(android.net.Uri.parse(url));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                progress.setVisibility(View.GONE);
                if (!sessionApplied && isCampus(url)) {
                    sessionApplied = true;
                    injectSession();
                }
            }
        });

        webView.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                progress.setProgress(newProgress);
            }

            @Override
            public void onReceivedTitle(WebView view, String pageTitle) {
                TextView t = findViewById(R.id.recharge_title);
                if (t != null && pageTitle != null && !pageTitle.isEmpty()) {
                    // 站点标题形如「推荐好友 · Lilyco」，只取前半段
                    String short_ = pageTitle.split("·")[0].trim();
                    t.setText(short_.isEmpty() ? "充值积分" : short_);
                }
            }
        });

        String target = getIntent().getStringExtra("url");
        webView.loadUrl(isCampus(target) ? target : URL_TOPUP);
    }

    private static boolean isCampus(String url) {
        if (url == null) return false;
        android.net.Uri uri = android.net.Uri.parse(url);
        return "https".equals(uri.getScheme()) && "lilyco42.top".equals(uri.getEncodedAuthority())
                && uri.getPath() != null && uri.getPath().startsWith("/campus/");
    }

    private boolean navigate(android.net.Uri uri) {
        if (isCampus(uri.toString())) return false;
        String scheme = uri.getScheme();
        if ("https".equals(scheme) || "alipays".equals(scheme)) {
            try {
                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, uri));
            } catch (android.content.ActivityNotFoundException e) {
                Toast.makeText(this, "未找到可打开此链接的应用", Toast.LENGTH_SHORT).show();
            }
        }
        return true;
    }

    private void injectSession() {
        String token = WebPointsManager.getToken(this);
        String js = "(function(){if(location.origin!=='https://lilyco42.top'||!location.pathname.startsWith('/campus/'))return;"
                + "const k='campus_session_v1',v=" + org.json.JSONObject.quote(token == null ? "" : token) + ";"
                + "if((localStorage.getItem(k)||'')!==v){if(v)localStorage.setItem(k,v);else localStorage.removeItem(k);location.reload();}})()";
        webView.evaluateJavascript(js, null);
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
            webView.destroy();
        }
        super.onDestroy();
    }
}
