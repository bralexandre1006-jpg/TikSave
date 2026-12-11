package be.rst.tiksave;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

class WebGrab {
    private static final String JS = "(function(){" +
            "var v=document.querySelector('video');" +
            "if(v){var s=v.currentSrc||v.src;if(s&&s.indexOf('http')==0)return 'V'+s;}" +
            "var hasVid=!!document.querySelector('.videoSpritePlayButton,.Embed video,[class*=PlayButton],[aria-label*=lay]');" +
            "if(hasVid&&!window.__ts){window.__ts=1;var b=document.querySelector('.videoSpritePlayButton,[class*=PlayButton],[aria-label*=lay],.EmbeddedMedia');if(b)b.click();}" +
            "var i=document.querySelector('img.EmbeddedMediaImage,.EmbeddedMedia img');" +
            "if(i&&i.src)return (hasVid?'p':'P')+i.src;return '';})()";

    private static final String X_HOOK = "(function(){if(window.__tsh)return;window.__tsh=1;" +
            "var R=/TweetDetail|TweetResultByRestId/;" +
            "function chk(u,t){try{if(u&&R.test(u)&&t)TS.j(t);}catch(e){}}" +
            "var o=XMLHttpRequest.prototype.open;XMLHttpRequest.prototype.open=function(m,u){var x=this;x.__u=String(u);" +
            "x.addEventListener('load',function(){try{if(x.responseType===''||x.responseType==='text')chk(x.__u,x.responseText);" +
            "else if(x.responseType==='json')chk(x.__u,JSON.stringify(x.response));}catch(e){}});return o.apply(this,arguments);};" +
            "var f=window.fetch;if(f)window.fetch=function(a){var u=a&&a.url?a.url:String(a);" +
            "return f.apply(this,arguments).then(function(r){if(R.test(u))r.clone().text().then(function(t){chk(u,t)});return r;});};})()";

    static boolean xLogged() {
        try {
            String c = android.webkit.CookieManager.getInstance().getCookie("https://x.com");
            return c != null && c.contains("auth_token=");
        } catch (Throwable t) {
            return false;
        }
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    static String xTweet(Context c, String id) throws InterruptedException {
        final String[] res = {null};
        final WebView[] wv = {null};
        CountDownLatch latch = new CountDownLatch(1);
        Handler h = new Handler(Looper.getMainLooper());
        h.post(() -> {
            try {
                WebView w = new WebView(c);
                wv[0] = w;
                w.getSettings().setJavaScriptEnabled(true);
                w.getSettings().setDomStorageEnabled(true);
                w.getSettings().setUserAgentString(UA);
                w.addJavascriptInterface(new Object() {
                    @android.webkit.JavascriptInterface
                    public void j(String s) {
                        if (res[0] == null && s != null && s.contains("\"" + id + "\"") && s.contains("legacy")) {
                            res[0] = s;
                            latch.countDown();
                        }
                    }
                }, "TS");
                w.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageStarted(WebView v, String u, android.graphics.Bitmap f) { v.evaluateJavascript(X_HOOK, null); }

                    @Override
                    public void onPageFinished(WebView v, String u) { v.evaluateJavascript(X_HOOK, null); }
                });
                w.loadUrl("https://x.com/i/status/" + id);
                int[] n = {0};
                Runnable[] poll = new Runnable[1];
                poll[0] = () -> {
                    if (latch.getCount() == 0) return;
                    w.evaluateJavascript(X_HOOK, null);
                    if (n[0] == 12 || n[0] == 30)
                        w.evaluateJavascript("history.pushState({},'','/home');dispatchEvent(new PopStateEvent('popstate'));" +
                                "setTimeout(function(){history.pushState({},'','/i/status/" + id + "');" +
                                "dispatchEvent(new PopStateEvent('popstate'));},1500);", null);
                    if (++n[0] < 50) h.postDelayed(poll[0], 400);
                    else latch.countDown();
                };
                h.postDelayed(poll[0], 300);
            } catch (Throwable t) {
                latch.countDown();
            }
        });
        latch.await(25, TimeUnit.SECONDS);
        h.post(() -> { if (wv[0] != null) { wv[0].stopLoading(); wv[0].destroy(); } });
        return res[0];
    }

    static final String UA = "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36";

    @SuppressLint("SetJavaScriptEnabled")
    static String grab(Context c, String url) throws InterruptedException {
        final String[] res = {null};
        final WebView[] wv = {null};
        CountDownLatch latch = new CountDownLatch(1);
        Handler h = new Handler(Looper.getMainLooper());
        h.post(() -> {
            try {
                WebView w = new WebView(c);
                wv[0] = w;
                w.getSettings().setJavaScriptEnabled(true);
                w.getSettings().setDomStorageEnabled(true);
                w.getSettings().setMediaPlaybackRequiresUserGesture(false);
                w.setWebViewClient(new WebViewClient() {
                    @Override
                    public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                        String u = r.getUrl().toString();
                        if (res[0] == null && u.contains(".mp4") && !u.contains("bytestart")
                                && (u.contains("cdninstagram") || u.contains("fbcdn"))) {
                            res[0] = "V" + u;
                            latch.countDown();
                        }
                        return null;
                    }
                });
                w.loadUrl(url);
                int[] n = {0};
                Runnable[] poll = new Runnable[1];
                poll[0] = () -> {
                    if (latch.getCount() == 0) return;
                    w.evaluateJavascript(JS, val -> {
                        String s = "";
                        try { s = new JSONArray("[" + val + "]").optString(0, ""); } catch (Exception ignored) {}
                        if (s.startsWith("V")) { res[0] = s; latch.countDown(); }
                        else if (s.startsWith("P") && n[0] > 3) { res[0] = s; latch.countDown(); }
                    });
                    if (++n[0] < 25) h.postDelayed(poll[0], 600);
                    else latch.countDown();
                };
                h.postDelayed(poll[0], 1500);
            } catch (Throwable t) {
                latch.countDown();
            }
        });
        latch.await(25, TimeUnit.SECONDS);
        h.post(() -> { if (wv[0] != null) { wv[0].stopLoading(); wv[0].destroy(); } });
        return res[0];
    }
}
