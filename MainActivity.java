package sa.shawahidi.personal;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

public class MainActivity extends Activity {
    WebView web;
    ValueCallback<Uri[]> pending;
    static final int PICK = 42;

    @Override
    public void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);

        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void printPdf() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        openPrintDialog();
                    }
                });
            }

            @JavascriptInterface
            public void goHome() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        web.loadUrl("file:///android_asset/index.html");
                    }
                });
            }
        }, "AndroidBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);

                String baseInject =
                    "(function(){" +
                    "window.open = function(u){ if(u){ location.href = u; } return window; };" +
                    "window.print = function(){ if(window.AndroidBridge && AndroidBridge.printPdf){ AndroidBridge.printPdf(); } };" +
                    "})();";
                view.evaluateJavascript(baseInject, null);

                if (url != null && url.startsWith("blob:")) {
                    String addBack =
                        "(function(){" +
                        "function addBtn(){" +
                        "if(document.getElementById('native-back-btn')) return true;" +
                        "var nodes = document.querySelectorAll('button, a, div, span, input');" +
                        "var target = null;" +
                        "for(var i=0;i<nodes.length;i++){" +
                        "var el = nodes[i];" +
                        "if(el.children.length <= 2){" +
                        "var t = (el.innerText || el.value || '').trim();" +
                        "if(t.indexOf('طباعة') !== -1 && t.indexOf('PDF') !== -1){" +
                        "target = el;" +
                        "}" +
                        "}" +
                        "}" +
                        "if(target && target.parentNode){" +
                        "var btn = document.createElement('button');" +
                        "btn.id = 'native-back-btn';" +
                        "btn.type = 'button';" +
                        "btn.innerText = 'عودة';" +
                        "btn.style.cssText = 'display:inline-block;background:#d32f2f;color:#fff;border:none;border-radius:8px;padding:10px 24px;font-size:16px;font-weight:bold;margin:0 10px;cursor:pointer;box-shadow:0 2px 5px rgba(0,0,0,0.2);font-family:inherit;';" +
                        "btn.onclick = function(e){ e.preventDefault(); e.stopPropagation(); if(window.AndroidBridge && AndroidBridge.goHome){ AndroidBridge.goHome(); } else { location.href = 'file:///android_asset/index.html'; } };" +
                        "target.parentNode.insertBefore(btn, target.nextSibling);" +
                        "return true;" +
                        "}" +
                        "return false;" +
                        "}" +
                        "setTimeout(addBtn, 300);" +
                        "setTimeout(addBtn, 800);" +
                        "setTimeout(addBtn, 1500);" +
                        "setTimeout(addBtn, 2500);" +
                        "})();";
                    view.evaluateJavascript(addBack, null);
                }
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

    private void openPrintDialog() {
        try {
            PrintManager printManager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
            String jobName = "Shawahid_" + System.currentTimeMillis() + ".pdf";
            PrintDocumentAdapter adapter = web.createPrintDocumentAdapter(jobName);
            PrintAttributes attrs = new PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .build();
            printManager.print(jobName, adapter, attrs);
        } catch (Exception e) {
            Toast.makeText(this, "خطأ في الطباعة: " + e.getMessage(), Toast.LENGTH_LONG).show();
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
        String url = web.getUrl();
        if (url == null || !url.startsWith("file:///android_asset/index.html")) {
            web.loadUrl("file:///android_asset/index.html");
        } else {
            super.onBackPressed();
        }
    }
}
