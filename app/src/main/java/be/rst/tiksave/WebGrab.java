package be.rst.tiksave;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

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

    private static final String ID = "__TWEET_ID__";
    private static final String X_HOOK = "(function(){" +
            "try{Object.defineProperty(document,'visibilityState',{get:function(){return 'visible'},configurable:true});" +
            "Object.defineProperty(document,'hidden',{get:function(){return false},configurable:true});" +
            "document.hasFocus=function(){return true};}catch(e){}" +
            "if(!window.requestIdleCallback||!window.__ric){window.__ric=1;window.requestIdleCallback=function(cb){return setTimeout(function(){cb({didTimeout:false,timeRemaining:function(){return 50}})},1)};}" +
            "if(!window.__raf){window.__raf=1;window.requestAnimationFrame=function(cb){return setTimeout(function(){cb(performance.now())},16)};" +
            "window.cancelAnimationFrame=function(i){clearTimeout(i)};try{document.dispatchEvent(new Event('visibilitychange'));}catch(e){}}" +
            "if(window.__tsh)return;window.__tsh=1;" +
            "var R=/TweetDetail|TweetResultByRestId|" + ID + "/;" +
            "function chk(u,t){try{if(u&&R.test(u)&&t)TS.j(t);}catch(e){}}" +
            "var o=XMLHttpRequest.prototype.open;XMLHttpRequest.prototype.open=function(m,u){var x=this;x.__u=String(u);" +
            "x.addEventListener('load',function(){try{if(x.responseType===''||x.responseType==='text')chk(x.__u,x.responseText);" +
            "else if(x.responseType==='json')chk(x.__u,JSON.stringify(x.response));}catch(e){}});return o.apply(this,arguments);};" +
            "var f=window.fetch;if(f)window.fetch=function(a){var u=a&&a.url?a.url:String(a);" +
            "return f.apply(this,arguments).then(function(r){if(R.test(u))r.clone().text().then(function(t){chk(u,t)});return r;});};})()";

    private static final String SCAN = "(function(){var s='';try{s+=JSON.stringify(window.__INITIAL_STATE__||'')}catch(e){}" +
            "s+=document.documentElement.innerHTML;var api=[];" +
            "try{performance.getEntriesByType('resource').forEach(function(e){s+=' '+e.name;" +
            "if(/api|graphql/.test(e.name))api.push(e.name.split('?')[0].split('/').slice(-1)[0])})}catch(e){}" +
            "var m=s.replace(/\\\\\\//g,'/').replace(/\\\\u002F/g,'/').match(/https:\\/\\/video\\.twimg\\.com\\/[^\"'\\s\\\\<>]+?\\.mp4/g)||[];" +
            "return JSON.stringify({mp4:m,api:api.slice(-40)});})()";

    static boolean xLogged() {
        try {
            String c = android.webkit.CookieManager.getInstance().getCookie("https://x.com");
            return c != null && c.contains("auth_token=");
        } catch (Throwable t) {
            return false;
        }
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    static String xTweet(Context c, String id, String page) throws InterruptedException {
        final String hook = X_HOOK.replace(ID, id);
        final String[] last = {""};
        final String[] res = {null};
        final WebView[] wv = {null};
        seen.setLength(0);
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
                android.view.ViewGroup hst = host;
                if (hst != null) hst.addView(w, 0, new android.view.ViewGroup.LayoutParams(-1, -1));
                else w.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
                if (hst == null) w.layout(0, 0, 1080, 2340);
                java.util.function.BiConsumer<String, java.util.Map<String, String>> onReq = (u, hdrs) -> {
                        if (u.contains("/graphql/")) {
                        String op = u.replaceAll(".*/graphql/[^/]+/([A-Za-z]+).*", "$1");
                        if (u.contains(id)) op += "[id]";
                        synchronized (seen) { if (seen.length() < 1500 && seen.indexOf(op + " ") < 0) seen.append(op).append(' '); }
                        if (res[0] == null && (u.contains(id) || op.startsWith("Tweet"))) {
                            try {
                                String body = replay(u, hdrs);
                                if (body.contains("\"" + id + "\"") && body.contains("legacy")) {
                                    res[0] = body;
                                    latch.countDown();
                                } else Downloader.log(c, "x " + op + ": " + body.substring(0, Math.min(160, body.length())));
                            } catch (Exception e) {
                                Downloader.log(c, "x " + op + " erreur: " + e.getMessage());
                            }
                        }
                    }
                };
                if (android.os.Build.VERSION.SDK_INT >= 24) try {
                    android.webkit.ServiceWorkerController.getInstance().setServiceWorkerClient(new android.webkit.ServiceWorkerClient() {
                        @Override
                        public WebResourceResponse shouldInterceptRequest(WebResourceRequest r) {
                            onReq.accept(r.getUrl().toString(), r.getRequestHeaders());
                            return null;
                        }
                    });
                } catch (Throwable ignored) {}
                w.setWebViewClient(new WebViewClient() {
                    @Override
                    public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                        onReq.accept(r.getUrl().toString(), r.getRequestHeaders());
                        return null;
                    }

                    @Override
                    public void onPageStarted(WebView v, String u, android.graphics.Bitmap f) { v.evaluateJavascript(hook, null); }

                    @Override
                    public void onPageFinished(WebView v, String u) { v.evaluateJavascript(hook, null); }
                });
                w.onResume();
                w.resumeTimers();
                w.loadUrl(page);
                int[] n = {0};
                Runnable[] poll = new Runnable[1];
                poll[0] = () -> {
                    if (latch.getCount() == 0) return;
                    w.evaluateJavascript(hook, null);
                    if (n[0] == 8 || n[0] == 25) last[0] += " → " + w.getUrl();
                    if (n[0] >= 10 && n[0] % 4 == 0) w.evaluateJavascript(SCAN, val -> {
                        try {
                            JSONObject o = new JSONObject(new JSONArray("[" + val + "]").getString(0));
                            JSONArray mp = o.optJSONArray("mp4");
                            String best = null;
                            long area = -1;
                            for (int i = 0; mp != null && i < mp.length(); i++) {
                                String u = mp.getString(i);
                                java.util.regex.Matcher m = java.util.regex.Pattern.compile("/(\\d+)x(\\d+)/").matcher(u);
                                long a = m.find() ? Long.parseLong(m.group(1)) * Long.parseLong(m.group(2)) : 0;
                                if (a > area) { area = a; best = u; }
                            }
                            if (n[0] == 40) last[0] += " | api: " + o.optJSONArray("api");
                            if (best != null && res[0] == null) { res[0] = "MP4:" + best; latch.countDown(); }
                        } catch (Exception ignored) {}
                    });
                    if (n[0] == 45) w.evaluateJavascript("(document.title+' | '+(document.body?document.body.innerText:'')).replace(/\\s+/g,' ').slice(0,300)",
                            val -> last[0] += " | écran: " + val);
                    if (n[0] == 25) w.loadUrl(page);
                    if (++n[0] < 50) h.postDelayed(poll[0], 400);
                    else latch.countDown();
                };
                h.postDelayed(poll[0], 300);
            } catch (Throwable t) {
                latch.countDown();
            }
        });
        latch.await(25, TimeUnit.SECONDS);
        Thread.sleep(300);
        Downloader.log(c, "x page:" + last[0]);
        Downloader.log(c, "x requêtes: " + (seen.length() == 0 ? "aucune" : seen));
        h.post(() -> {
            if (wv[0] == null) return;
            wv[0].stopLoading();
            if (wv[0].getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) wv[0].getParent()).removeView(wv[0]);
            wv[0].destroy();
        });
        return res[0];
    }

    private static String replay(String url, java.util.Map<String, String> hdr) throws Exception {
        java.net.HttpURLConnection con = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        if (hdr != null) for (java.util.Map.Entry<String, String> e : hdr.entrySet())
            con.setRequestProperty(e.getKey(), e.getValue());
        String ck = android.webkit.CookieManager.getInstance().getCookie(url);
        if (ck != null) {
            con.setRequestProperty("Cookie", ck);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("ct0=([^;]+)").matcher(ck);
            if (m.find() && (hdr == null || !hdr.containsKey("x-csrf-token"))) con.setRequestProperty("x-csrf-token", m.group(1));
        }
        if (hdr == null || !hdr.containsKey("authorization")) {
            con.setRequestProperty("authorization", "Bearer " + X_BEARER);
            con.setRequestProperty("x-twitter-auth-type", "OAuth2Session");
            con.setRequestProperty("x-twitter-active-user", "yes");
        }
        con.setRequestProperty("User-Agent", UA);
        con.setConnectTimeout(15000);
        con.setReadTimeout(20000);
        int code = con.getResponseCode();
        java.io.InputStream in = code < 400 ? con.getInputStream() : con.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(in, "UTF-8"))) {
            String l;
            while ((l = br.readLine()) != null) sb.append(l);
        }
        if (code >= 400) throw new Exception("HTTP " + code + " " + sb.substring(0, Math.min(120, sb.length())));
        return sb.toString();
    }

    private static final String X_BEARER = "AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA";
    private static final StringBuffer seen = new StringBuffer();

    static volatile android.view.ViewGroup host;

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
