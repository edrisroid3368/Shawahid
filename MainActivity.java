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
    boolean skipped = false;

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
        s.setSupportMultipleWindows(false);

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
        }, "AndroidPrint");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                String inject =
                    "(function(){" +
                    "window.open = function(u){ location.href = u; return window; };" +
                    "window.print = function(){ if(window.AndroidPrint && AndroidPrint.printPdf) AndroidPrint.printPdf(); };" +
                    "})();";
                view.evaluateJavascript(inject, null);

                if (!skipped && url != null && url.indexOf("index.html") != -1) {
                    skipped = true;
                    String autoClick =
                        "(function(){" +
                        "setTimeout(function(){" +
                        "var els = document.querySelectorAll('button, a, div, span, input');" +
                        "var target = null;" +
                        "for(var i=0;i<els.length;i++){" +
                        "var t = (els[i].innerText || els[i].value || '').trim();" +
                        "if(t.indexOf('تقرير كامل') !== -1){ target = els[i]; break; }" +
                        "}" +
                        "if(!target){" +
                        "for(var i=0;i<els.length;i++){" +
                        "var t = (els[i].innerText || els[i].value || '').trim();" +
                        "if(t.indexOf('طباعة') !== -1){ target = els[i]; break; }" +
                        "}" +
                        "}" +
                        "if(target) target.click();" +
                        "}, 600);" +
                        "})();";
                    view.evaluateJavascript(autoClick, null);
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
        if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
