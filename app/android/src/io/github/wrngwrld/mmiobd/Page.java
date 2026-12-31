package io.github.wrngwrld.mmiobd;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.util.function.Consumer;
import org.json.JSONException;
import org.json.JSONObject;

/** A page of web/ that works behind Android's own controls: one of ../Shared's scripts, which Look serves with it, says what it knows as JSON and takes orders */
@SuppressLint("ViewConstructor")
final class Page extends WebView {
    interface Host { /** the car wants its PIN again */ void lost(); /** the phone was short of memory */ void gone(); void browse(Uri u); }
    private final Handler main = new Handler(Looper.getMainLooper()); private boolean over;

    @SuppressLint({ "SetJavaScriptEnabled", "AddJavascriptInterface" })
    Page(Activity app, Site site, String file, Host host, Consumer<JSONObject> heard) {
        super(app); String origin = site.origin(); setBackgroundColor(Color.BLACK); setOverScrollMode(OVER_SCROLL_NEVER); setVerticalScrollBarEnabled(false); WebSettings s = getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setMediaPlaybackRequiresUserGesture(false); s.setTextZoom(100); s.setUserAgentString(s.getUserAgentString() + " MMI-App");      // what the page knows this app by: web/js/car.js
        setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                Uri u = r.getUrl(); if (!u.toString().startsWith(origin + "/")) { if ("https".equals(u.getScheme()) || "http".equals(u.getScheme())) host.browse(u); return true; }
                if ("/".equals(u.getPath())) { main.post(() -> { if (!over) host.lost(); }); return true; } return false;
            }
            @Override public boolean onRenderProcessGone(WebView w, RenderProcessGoneDetail d) { main.post(() -> { if (!over) host.gone(); }); return true; }
        });
        setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsAlert(WebView w, String u, String m, JsResult r) { new AlertDialog.Builder(app).setMessage(m).setPositiveButton("OK", null).setOnDismissListener(d -> r.confirm()).show(); return true; }
            @Override public boolean onJsConfirm(WebView w, String u, String m, JsResult r) { new AlertDialog.Builder(app).setMessage(m).setPositiveButton("OK", (d, i) -> r.confirm()).setNegativeButton(Text.of("Abbrechen", "Cancel"), (d, i) -> r.cancel()).setOnCancelListener(d -> r.cancel()).show(); return true; }
        });
        addJavascriptInterface(new Object() { @JavascriptInterface public void look(String json) { main.post(() -> { if (!over) try { heard.accept(new JSONObject(json)); } catch (JSONException e) { android.util.Log.w("mmi", e); } }); } }, "nativeApp");
        // the folder's name as on the page of the test versions: worker.js then has the MMI show what the car says about its lamps
        CookieManager.getInstance().setAcceptCookie(true); CookieManager.getInstance().setCookie(origin, site.key + "; Path=/; HttpOnly; SameSite=Strict", ok -> { if (!over) loadUrl(origin + "/develop/web/" + file); });
    }
    /** native.NAME(...) in the page */
    void call(String name, Object... with) {
        if (over) return; StringBuilder s = new StringBuilder("native.").append(name).append('('); for (int i = 0; i < with.length; i++) { if (i > 0) s.append(','); s.append(with[i] instanceof String ? JSONObject.quote((String) with[i]) : String.valueOf(with[i])); } evaluateJavascript(s.append(')').toString(), null);
    }
    void end() { over = true; if (getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) getParent()).removeView(this); destroy(); }
}
