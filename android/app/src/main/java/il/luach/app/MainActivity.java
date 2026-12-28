package il.luach.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** מסך האפליקציה: הלוח עצמו (האתר), עם גשר לווידג'טים ולהתראה. */
public class MainActivity extends Activity {
    static final String URL = "https://yaakovel10-hash.github.io/Luach/";
    static final String HOST = "yaakovel10-hash.github.io";
    static volatile boolean visible;
    WebView web;
    GeolocationPermissions.Callback geoCb;
    android.webkit.ValueCallback<Uri[]> fileCb;
    String geoOrigin;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setGeolocationEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUserAgentString(s.getUserAgentString() + " LuachApp/1");
        web.addJavascriptInterface(new Bridge(), "LuachNative");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, android.webkit.ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try { startActivityForResult(p.createIntent(), 3); } catch (Exception e) { fileCb = null; return false; }
                return true;
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) { cb.invoke(origin, true, false); return; }
                geoCb = cb; geoOrigin = origin;
                requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, 2);
            }
        });
        String go = getIntent().getStringExtra("go");
        web.loadUrl(URL + (go != null ? "#" + go : ""));

        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        DateService.start(this);
        new Thread(() -> Ticker.refresh(getApplicationContext())).start();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] p, int[] res) {
        if (req == 1) DateService.start(this);
        if (req == 2 && geoCb != null) {
            boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
            geoCb.invoke(geoOrigin, ok, false);
            geoCb = null;
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == 3 && fileCb != null) { fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data)); fileCb = null; return; }
        super.onActivityResult(req, res, data);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        String go = i.getStringExtra("go");
        if (go != null && web != null) web.evaluateJavascript("location.hash=" + org.json.JSONObject.quote(go), null);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(function(){var o=document.querySelector('.ov.on,.dov.on');if(o){document.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}));return 1}return 0})()",
                v -> { if (!"1".equals(v)) moveTaskToBack(true); });
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        if (web != null) web.onResume();
    }

    @Override
    protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
        visible = false;
        new Thread(() -> Icons.apply(getApplicationContext())).start();
    }

    final class Bridge {
        @JavascriptInterface
        public void save(String json) {
            Store.save(getApplicationContext(), json);
            Ticker.refresh(getApplicationContext());
        }

        @JavascriptInterface
        public String takeOps() { return Store.takeOps(getApplicationContext()); }

        @JavascriptInterface
        public void open(String url) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public int version() { return 1; }

        @JavascriptInterface
        public void theme(boolean dark) {
            runOnUiThread(() -> {
                int bg = dark ? Color.BLACK : 0xFFFCFCFC;
                getWindow().setStatusBarColor(bg);
                getWindow().setNavigationBarColor(bg);
                web.setBackgroundColor(bg);
                if (Build.VERSION.SDK_INT >= 30 && getWindow().getInsetsController() != null) {
                    int f = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    getWindow().getInsetsController().setSystemBarsAppearance(dark ? 0 : f, f);
                }
            });
        }
    }
}
