package vn.nguyennhi.tivi;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.webkit.WebViewAssetLoader;

import java.io.IOException;
import java.util.Set;

public class MainActivity extends Activity {

    // Trang nằm trong APK nhưng chạy dưới một địa chỉ https ảo, để localStorage,
    // fetch và Worker của HLS.js hoạt động như trên web (file:// thì không).
    private static final String HOST = WebViewAssetLoader.DEFAULT_DOMAIN;
    private static final String HOME = "https://" + HOST + "/assets/tv.html";

    private static final String HLS_URL =
            "https://cdn.jsdelivr.net/npm/hls.js@1.6.13/dist/hls.min.js";
    private static final String HLS_ASSET = "lib/hls-1.6.13.min.js";

    // Các trang được phép mở từ màn hình Tivi. Địa chỉ khác là quảng cáo bật ra
    // từ kênh nhúng nên bị bỏ qua. Thêm liên kết mới vào tv.html thì thêm vào đây.
    private static final Set<String> TV_LINKS =
            Set.of("tv360.vn", "motchillzi.im", "truyentuoitho.com");

    private FrameLayout root;
    private WebView web;
    private View fullscreenView;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private long lastBackAt;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root = new FrameLayout(this);
        setContentView(root);
        createWebView();
        web.loadUrl(HOME);
    }

    private void createWebView() {
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);                    // nhớ kênh xem gần nhất
        s.setMediaPlaybackRequiresUserGesture(false);    // tự phát có tiếng
        s.setAllowFileAccess(false);
        web.setWebViewClient(new PageClient());
        web.setWebChromeClient(new FullscreenClient());
        root.addView(web, matchParent());
        web.requestFocus();
    }

    private static FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private class PageClient extends WebViewClient {
        private final WebViewAssetLoader assets = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(MainActivity.this))
                .build();

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            if (HLS_URL.equals(r.getUrl().toString())) {
                try {
                    return new WebResourceResponse("text/javascript", "utf-8", getAssets().open(HLS_ASSET));
                } catch (IOException e) {
                    return null;    // tải từ mạng như bình thường
                }
            }
            return assets.shouldInterceptRequest(r.getUrl());
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri url = r.getUrl();
            if (!r.isForMainFrame() || HOST.equals(url.getHost())) return false;
            if (!isTvPage() || TV_LINKS.contains(url.getHost())) openInBrowser(url);
            return true;
        }

        // Tiến trình WebView bị hệ thống dừng (thiếu RAM): dựng lại thay vì để ứng dụng sập.
        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            exitFullscreen();
            root.removeView(v);
            v.destroy();
            createWebView();
            web.loadUrl(HOME);
            return true;
        }
    }

    private class FullscreenClient extends WebChromeClient {
        // Khung trống 16:9 thay cho biểu tượng ▶ xám mặc định của WebView khi chưa có hình.
        @Override
        public Bitmap getDefaultVideoPoster() {
            return Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888);
        }

        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (fullscreenView != null) {
                callback.onCustomViewHidden();
                return;
            }
            fullscreenView = view;
            fullscreenCallback = callback;
            root.addView(view, matchParent());
            view.requestFocus();
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            hideSystemBars(true);
        }

        @Override
        public void onHideCustomView() {
            exitFullscreen();
        }
    }

    private void exitFullscreen() {
        if (fullscreenView == null) return;
        root.removeView(fullscreenView);
        fullscreenView = null;
        WebChromeClient.CustomViewCallback callback = fullscreenCallback;
        fullscreenCallback = null;
        callback.onCustomViewHidden();
        hideSystemBars(false);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        web.requestFocus();
    }

    @SuppressWarnings("deprecation")    // vẫn cần cho Android 8–10
    private void hideSystemBars(boolean hide) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Cờ SYSTEM_UI_FLAG cũ làm mất nút điều hướng sau khi thoát toàn màn hình trên Android 11.
            WindowInsetsController bars = getWindow().getInsetsController();
            if (hide) {
                bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                bars.hide(WindowInsets.Type.systemBars());
            } else {
                bars.show(WindowInsets.Type.systemBars());
            }
            return;
        }
        getWindow().getDecorView().setSystemUiVisibility(hide
                ? View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    private boolean isTvPage() {
        String url = web.getUrl();
        return url != null && url.startsWith(HOME);
    }

    private void openInBrowser(Uri url) {
        String scheme = url.getScheme();
        if (!"https".equals(scheme) && !"http".equals(scheme)) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    // Back: thoát toàn màn hình → đóng danh sách kênh → về Tivi → nhấn hai lần để thoát.
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (fullscreenView != null) {
            exitFullscreen();
        } else if (!isTvPage()) {
            web.loadUrl(HOME);
        } else {
            web.evaluateJavascript(
                    "(function(){var a=document.getElementById('app');"
                            + "if(!a||!a.classList.contains('menu-open'))return false;"
                            + "setMenu(false);return true})()",
                    closed -> { if (!"true".equals(closed)) confirmExit(); });
        }
    }

    private void confirmExit() {
        long now = SystemClock.elapsedRealtime();
        if (lastBackAt != 0 && now - lastBackAt < 2000) {
            finish();
            return;
        }
        lastBackAt = now;
        Toast.makeText(this, R.string.press_back_again, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onStop() {
        web.onPause();
        super.onStop();
    }

    @Override
    protected void onStart() {
        super.onStart();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        root.removeView(web);
        web.destroy();
        super.onDestroy();
    }
}
