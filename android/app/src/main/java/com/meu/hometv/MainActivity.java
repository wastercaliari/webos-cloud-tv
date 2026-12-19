package com.meu.hometv;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.UiModeManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private static final String APP_URL = "file:///android_asset/www/index.html";

    // Mapeia os IDs canônicos do app (webOS) para pacotes Android/Android TV (ordem = prioridade).
    private static final Map<String, String[]> PKG_MAP = new LinkedHashMap<>();
    private static final Map<String, String> REVERSE_MAP = new HashMap<>();

    static {
        PKG_MAP.put("netflix", new String[]{"com.netflix.ninja", "com.netflix.mediaclient"});
        PKG_MAP.put("youtube.leanback.v4", new String[]{"com.google.android.youtube.tv", "com.google.android.youtube"});
        PKG_MAP.put("amazon", new String[]{"com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient"});
        PKG_MAP.put("com.disney.disneyplus-prod", new String[]{"com.disney.disneyplus"});
        PKG_MAP.put("com.wbd.stream", new String[]{"com.wbd.stream", "com.hbo.hbonow"});
        PKG_MAP.put("com.hbo.hbomax", new String[]{"com.hbo.hbonow", "com.wbd.stream"});
        PKG_MAP.put("globoplaywebos", new String[]{"com.globo.globotv"});
        PKG_MAP.put("com.apple.appletv", new String[]{"com.apple.atve.androidtv.appletv", "com.apple.atve.sony.appletv"});
        PKG_MAP.put("paramount-plus", new String[]{"com.cbs.ott", "com.cbs.ca"});
        PKG_MAP.put("com.crunchyroll.webapp", new String[]{"com.crunchyroll.crunchyroid"});
        PKG_MAP.put("pluto-tv", new String[]{"tv.pluto.android"});
        PKG_MAP.put("spotify-beehive", new String[]{"com.spotify.tv.android", "com.spotify.music"});
        PKG_MAP.put("tv.twitch.tv.starshot.lg", new String[]{"tv.twitch.android.app"});
        PKG_MAP.put("cdp-30", new String[]{"com.plexapp.android"});
        PKG_MAP.put("org.jellyfin.webos", new String[]{"org.jellyfin.androidtv", "org.jellyfin.mobile"});
        PKG_MAP.put("com.instantbits.cast.webvideo", new String[]{"com.instantbits.cast.webvideo"});
        for (Map.Entry<String, String[]> e : PKG_MAP.entrySet()) {
            for (String pkg : e.getValue()) {
                if (!REVERSE_MAP.containsKey(pkg)) REVERSE_MAP.put(pkg, e.getKey());
            }
        }
    }

    private FrameLayout root;
    private WebView webView;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private long lastBackAt = 0;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (!BuildConfig.IS_MOBILE) {
            hideSystemUI();
        }

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0e0e10"));
        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0e0e10"));
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(!BuildConfig.IS_MOBILE);
        s.setLoadWithOverviewMode(!BuildConfig.IS_MOBILE);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme) || "file".equalsIgnoreCase(scheme)) {
                    return false;
                }
                return true;
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCallback = callback;
                webView.setVisibility(View.GONE);
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                hideSystemUI();
            }

            @Override
            public void onHideCustomView() {
                exitCustomView();
            }
        });

        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        webView.loadUrl(APP_URL);
        webView.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!BuildConfig.IS_MOBILE || customView != null) {
            hideSystemUI();
        }
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) webView.destroy();
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUI() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }

    private void exitCustomView() {
        if (customView == null) return;
        root.removeView(customView);
        customView = null;
        if (customCallback != null) {
            customCallback.onCustomViewHidden();
            customCallback = null;
        }
        webView.setVisibility(View.VISIBLE);
        if (!BuildConfig.IS_MOBILE) {
            hideSystemUI();
        } else {
            showSystemUI();
        }
    }

    @SuppressWarnings("deprecation")
    private void showSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (customView != null) {
            exitCustomView();
            return;
        }
        String current = webView.getUrl() != null ? webView.getUrl() : "";
        if (!current.startsWith("file:///android_asset/www/")) {
            if (webView.canGoBack()) {
                webView.goBack();
            } else {
                webView.loadUrl(APP_URL);
            }
            return;
        }
        webView.evaluateJavascript(
                "(function(){var k=!!(window.inCatalog||(document.querySelector('.overlay:not(.hidden)'))||(document.activeElement&&document.activeElement._slide&&document.activeElement._slide.browsing));if(window.goBack)window.goBack();return k;})()",
                value -> {
                    if ("true".equals(value)) return;
                    long now = System.currentTimeMillis();
                    if (now - lastBackAt < 2000) {
                        finish();
                    } else {
                        lastBackAt = now;
                        Toast.makeText(MainActivity.this, "Pressione Voltar novamente para sair", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private boolean isSafeHttpUrl(String url) {
        if (url == null || url.isEmpty()) return false;
        Uri u = Uri.parse(url);
        String s = u.getScheme();
        return "http".equalsIgnoreCase(s) || "https".equalsIgnoreCase(s);
    }

    private Intent findLaunchIntent(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        return i;
    }

    public class AndroidBridge {
        @JavascriptInterface
        public boolean isMobile() {
            return BuildConfig.IS_MOBILE;
        }

        @JavascriptInterface
        public boolean isTv() {
            if (BuildConfig.IS_MOBILE) return false;
            UiModeManager um = (UiModeManager) getSystemService(UI_MODE_SERVICE);
            return um != null && um.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
        }

        @JavascriptInterface
        public boolean launchApp(String appId, String targetUrl) {
            try {
                if ("com.palm.app.settings".equals(appId)) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return true;
                }
                if ("com.webos.app.browser".equals(appId) || isSafeHttpUrl(targetUrl)) {
                    if (isSafeHttpUrl(targetUrl)) {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        return true;
                    }
                    if ("com.webos.app.browser".equals(appId)) {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        return true;
                    }
                }
                String[] candidates = PKG_MAP.get(appId);
                if (candidates != null) {
                    for (String pkg : candidates) {
                        Intent i = findLaunchIntent(pkg);
                        if (i != null) {
                            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            return true;
                        }
                    }
                    return false;
                }
                Intent direct = findLaunchIntent(appId);
                if (direct != null) {
                    startActivity(direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return true;
                }
            } catch (Exception ignored) {
            }
            return false;
        }

        @JavascriptInterface
        public String listApps() {
            JSONArray out = new JSONArray();
            Set<String> seen = new HashSet<>();
            PackageManager pm = getPackageManager();
            String selfPkg = getPackageName();
            String[] categories = new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};
            try {
                for (String cat : categories) {
                    Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat);
                    List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
                    if (list == null) continue;
                    for (ResolveInfo ri : list) {
                        if (ri.activityInfo == null) continue;
                        String pkg = ri.activityInfo.packageName;
                        if (selfPkg.equals(pkg)) continue;
                        String id = REVERSE_MAP.containsKey(pkg) ? REVERSE_MAP.get(pkg) : pkg;
                        if (!seen.add(id)) continue;
                        CharSequence label = ri.loadLabel(pm);
                        JSONObject o = new JSONObject();
                        o.put("id", id);
                        o.put("name", label != null ? label.toString() : pkg);
                        out.put(o);
                    }
                }
            } catch (Exception ignored) {
            }
            return out.toString();
        }
    }
}
