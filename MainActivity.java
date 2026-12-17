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
import java.io.OutputStream;

public class MainActivity extends Activity {
    WebView web;
    ValueCallback<Uri[]> pending;
    static final int PICK = 42;
    static final int SAVE = 43;
    String saveName;
    String saveData;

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

            @JavascriptInterface
            public void saveFile(final String name, final String content) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        saveName = name;
                        saveData = content;
                        try {
                            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                            i.addCategory(Intent.CATEGORY_OPENABLE);
                            i.setType("application/json");
                            i.putExtra(Intent.EXTRA_TITLE, name);
                            startActivityForResult(i, SAVE);
                        } catch (Exception e) {
                            saveData = null;
                            Toast.makeText(MainActivity.this, "تعذر فتح نافذة الحفظ: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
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
                injectWatcher(view);
                injectDownloadHook(view);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, final android.webkit.JsResult result) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setCancelable(false)
                        .setPositiveButton("حسنًا", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) { result.confirm(); }
                        })
                        .show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, final android.webkit.JsResult result) {
                new android.app.AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setCancelable(false)
                        .setPositiveButton("حسنًا", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) { result.confirm(); }
                        })
                        .setNegativeButton("إلغاء", new android.content.DialogInterface.OnClickListener() {
                            public void onClick(android.content.DialogInterface d, int w) { result.cancel(); }
                        })
                        .show();
                return true;
            }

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

    private void injectWatcher(WebView view) {
        String js =
            "(function(){" +
            "if(!window.__origOpen){ window.__origOpen = window.open; }" +
            "window.open = function(u){ if(u){ window.location.href = u; } return window; };" +
            "window.print = function(){ if(window.AndroidBridge && AndroidBridge.printPdf){ AndroidBridge.printPdf(); } };" +
            "function injectInDoc(doc){" +
            "  try {" +
            "    var existing = doc.getElementById('native-back-btn');" +
            "    if(existing){" +
            "      var r = existing.getBoundingClientRect();" +
            "      if(r.width > 0 && r.height > 0) return;" +
            "    }" +
            "    var candidates = doc.querySelectorAll('button, a, div, span, input');" +
            "    var target = null;" +
            "    for(var i=0;i<candidates.length;i++){" +
            "      var el = candidates[i];" +
            "      if(el.id === 'native-back-btn') continue;" +
            "      var rect = el.getBoundingClientRect();" +
            "      if(rect.width === 0 || rect.height === 0) continue;" +
            "      var st = doc.defaultView.getComputedStyle(el);" +
            "      if(st.display === 'none' || st.visibility === 'hidden' || st.opacity === '0') continue;" +
            "      var text = (el.innerText || el.value || '').trim();" +
            "      if(!text) continue;" +
            "      var hasPrint = text.indexOf('طباعة') !== -1;" +
            "      var hasPdf = text.indexOf('PDF') !== -1 || text.indexOf('pdf') !== -1;" +
            "      if(hasPrint && hasPdf){" +
            "        var childMatches = false;" +
            "        var kids = el.querySelectorAll('*');" +
            "        for(var j=0;j<kids.length;j++){" +
            "          var ct = (kids[j].innerText || kids[j].value || '').trim();" +
            "          if(ct.indexOf('طباعة') !== -1 && (ct.indexOf('PDF') !== -1 || ct.indexOf('pdf') !== -1)){" +
            "            var kr = kids[j].getBoundingClientRect();" +
            "            if(kr.width > 0 && kr.height > 0){ childMatches = true; break; }" +
            "          }" +
            "        }" +
            "        if(!childMatches){ target = el; break; }" +
            "      }" +
            "    }" +
            "    if(target && target.parentNode){" +
            "      var btn = doc.createElement('button');" +
            "      btn.id = 'native-back-btn';" +
            "      btn.type = 'button';" +
            "      btn.innerText = 'عودة';" +
            "      btn.style.cssText = 'display:inline-block;background:#d32f2f;color:#ffffff;border:none;border-radius:8px;padding:10px 24px;font-size:16px;font-weight:bold;margin:0 8px;cursor:pointer;box-shadow:0 2px 5px rgba(0,0,0,0.25);font-family:inherit;vertical-align:middle;z-index:99999;';" +
            "      btn.onclick = function(e){" +
            "        e.preventDefault(); e.stopPropagation();" +
            "        if(window.AndroidBridge && AndroidBridge.goHome){ AndroidBridge.goHome(); }" +
            "        else { window.location.href = 'file:///android_asset/index.html'; }" +
            "      };" +
            "      target.parentNode.insertBefore(btn, target.nextSibling);" +
            "    }" +
            "  } catch(e) {}" +
            "}" +
            "function runAll(){" +
            "  injectInDoc(document);" +
            "  var iframes = document.querySelectorAll('iframe');" +
            "  for(var k=0;k<iframes.length;k++){" +
            "    try { if(iframes[k].contentDocument){ injectInDoc(iframes[k].contentDocument); } } catch(e){}" +
            "  }" +
            "}" +
            "runAll();" +
            "if(!window.__nativeBackInterval){ window.__nativeBackInterval = setInterval(runAll, 500); }" +
            "})();";
        view.evaluateJavascript(js, null);
    }

    // WebView ignores <a download> for blob: URLs, so hand the backup file to native code instead.
    private void injectDownloadHook(WebView view) {
        String js =
            "(function(){" +
            "if(window.__dlHook) return; window.__dlHook = true;" +
            "var orig = HTMLAnchorElement.prototype.click;" +
            "HTMLAnchorElement.prototype.click = function(){" +
            "  try {" +
            "    if(this.download && this.href && this.href.indexOf('blob:') === 0 && window.AndroidBridge && AndroidBridge.saveFile){" +
            "      var name = this.download, href = this.href, x = new XMLHttpRequest();" +
            "      x.open('GET', href); x.responseType = 'text';" +
            "      x.onload = function(){ AndroidBridge.saveFile(name, x.responseText); };" +
            "      x.onerror = function(){ alert('تعذر إنشاء النسخة الاحتياطية'); };" +
            "      x.send();" +
            "      return;" +
            "    }" +
            "  } catch(e) {}" +
            "  return orig.apply(this, arguments);" +
            "};" +
            "})();";
        view.evaluateJavascript(js, null);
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
        if (request == SAVE) {
            if (result == RESULT_OK && data != null && data.getData() != null && saveData != null) {
                try {
                    OutputStream os = getContentResolver().openOutputStream(data.getData(), "wt");
                    os.write(saveData.getBytes("UTF-8"));
                    os.close();
                    Toast.makeText(this, "تم حفظ النسخة الاحتياطية", Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(this, "تعذر حفظ الملف: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
            saveData = null;
            return;
        }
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
            return;
        }
        // The print report is written into the same document (the URL does not change),
        // so detect it by its #report element and go back to the home screen instead of exiting.
        web.evaluateJavascript("(function(){return !!document.getElementById('report');})()", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String value) {
                if ("true".equals(value)) {
                    web.loadUrl("file:///android_asset/index.html");
                } else {
                    MainActivity.super.onBackPressed();
                }
            }
        });
    }
}
