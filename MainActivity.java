package sa.shawahidi.personal;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;

public class MainActivity extends Activity {
    WebView web;
    Button backBtn;
    ValueCallback<Uri[]> pending;
    static final int PICK = 42;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // شريط علوي بسيط لزر الرجوع
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setBackgroundColor(Color.parseColor("#F3F4F6"));
        topBar.setPadding(16, 12, 16, 12);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        backBtn = new Button(this);
        backBtn.setText("← رجوع");
        backBtn.setOnClickListener(v -> handleBack());
        topBar.addView(backBtn);

        root.addView(topBar);

        web = new WebView(this);
        web.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0, 1f));
        root.addView(web);

        setContentView(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String url = uri.toString();

                // إذا كان الرابط ملف PDF أو رابط خارجي، يمكن فتحه أو إبقاءه داخل WebView حسب حاجتك
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    // افتحه في متصفح خارجي أو عارض PDF إذا لزم الأمر:
                    if (url.toLowerCase().contains(".pdf")) {
                        try {
                            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                            return true;
                        } catch (Exception ignored) {}
                    }
                }
                return false; // تحميل داخل نفس WebView
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // يمكنك إظهار زر الرجوع أو إخفاؤه حسب الصفحة أو إمكانية الرجوع
                backBtn.setVisibility(view.canGoBack() ? View.VISIBLE : View.VISIBLE);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pending != null) pending.onReceiveValue(null);
                pending = callback;
                try {
                    startActivityForResult(params.createIntent(), PICK);
                    return true;
                } catch (Exception e) {
                    pending = null;
                    return false;
                }
            }
        });

        web.loadUrl("file:///android_asset/index.html");
    }

    private void handleBack() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            // إذا لم يكن هناك تاريخ رجوع في WebView، يمكنك إرسال إشارة لـ JS للعودة للقائمة الرئيسية
            web.evaluateJavascript(
                "if (typeof closePrintView === 'function') { closePrintView(); } else { history.back(); }",
                null
            );
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK && pending != null) {
            pending.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            pending = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            // جرّب إغلاق عرض الطباعة في الويب أولاً قبل الخروج من التطبيق
            web.evaluateJavascript(
                "if (window.__canCloseModal) { window.__closeModal(); } else { androidExit(); }",
                null
            );
        }
    }
}
