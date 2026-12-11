package be.rst.tiksave;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

public class XLoginActivity extends Activity {
    private WebView w;
    private boolean done;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        root.setFitsSystemWindows(true);
        w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.getSettings().setUserAgentString(WebGrab.UA);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView v, String u) { check(); }

            @Override
            public void doUpdateVisitedHistory(WebView v, String u, boolean r) { check(); }
        });
        root.addView(w);
        setContentView(root);
        w.loadUrl("https://x.com/i/flow/login");
    }

    private void check() {
        if (done || !WebGrab.xLogged()) return;
        done = true;
        CookieManager.getInstance().flush();
        Toast.makeText(this, "Compte X connecté ✔", Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    public void onBackPressed() {
        if (w.canGoBack()) w.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        w.destroy();
        super.onDestroy();
    }
}
