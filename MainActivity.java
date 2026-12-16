package sa.shawahidi.personal;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.annotation.RequiresApi;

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
                        saveAsPdf();
                    }
                });
            }
        }, "AndroidPrint");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(
                    "if (window.print) { window.print = function(){ AndroidPrint.printPdf(); }; }",
                    null
                );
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

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private void saveAsPdf() {
        try {
            final String fileName = "Shawahid_" + System.currentTimeMillis() + ".pdf";
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

            final Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                Toast.makeText(this, "تعذر إنشاء ملف PDF", Toast.LENGTH_LONG).show();
                return;
            }

            final ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(uri, "w");
            if (pfd == null) {
                Toast.makeText(this, "تعذر فتح ملف PDF", Toast.LENGTH_LONG).show();
                return;
            }

            PrintAttributes attrs = new PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .build();

            final PrintDocumentAdapter adapter = web.createPrintDocumentAdapter(fileName);

            adapter.onLayout(null, attrs, null, new PrintDocumentAdapter.LayoutResultCallback() {
                @Override
                public void onLayoutFinished(PrintDocumentInfo info, boolean changed) {
                    adapter.onWrite(new PageRange[]{PageRange.ALL_PAGES}, pfd, new CancellationSignal(), new PrintDocumentAdapter.WriteResultCallback() {
                        @Override
                        public void onWriteFinished(PageRange[] pages) {
                            try { pfd.close(); } catch (Exception ignored) {}
                            Toast.makeText(MainActivity.this, "تم حفظ PDF في التنزيلات: " + fileName, Toast.LENGTH_LONG).show();
                        }

                        @Override
                        public void onWriteFailed(CharSequence error) {
                            try { pfd.close(); } catch (Exception ignored) {}
                            Toast.makeText(MainActivity.this, "فشل حفظ PDF: " + error, Toast.LENGTH_LONG).show();
                        }

                        @Override
                        public void onWriteCancelled() {
                            try { pfd.close(); } catch (Exception ignored) {}
                            Toast.makeText(MainActivity.this, "تم إلغاء حفظ PDF", Toast.LENGTH_LONG).show();
                        }
                    });
                }

                @Override
                public void onLayoutFailed(CharSequence error) {
                    Toast.makeText(MainActivity.this, "فشل تجهيز الصفحة: " + error, Toast.LENGTH_LONG).show();
                }

                @Override
                public void onLayoutCancelled() {
                    Toast.makeText(MainActivity.this, "تم إلغاء تجهيز الصفحة", Toast.LENGTH_LONG).show();
                }
            }, null); // المعامل الخامس (Bundle) موجود هنا
        } catch (Exception e) {
            Toast.makeText(this, "حدث خطأ أثناء حفظ PDF", Toast.LENGTH_LONG).show();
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
        if (url == null || !url.endsWith("index.html")) {
            web.loadUrl("file:///android_asset/index.html");
        } else {
            super.onBackPressed();
        }
    }
}
