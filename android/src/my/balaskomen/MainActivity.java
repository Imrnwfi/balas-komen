package my.balaskomen;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

/** Memaparkan laman pengurus yang sama seperti web, terus dari dalam app. */
public class MainActivity extends Activity {
    private static final String PAGE = "file:///android_asset/index.html";
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(getResources().getColor(R.color.paper));
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "BalasApp");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                // Hanya laman dalaman boleh dibuka di sini kerana ia ada akses kepada data.
                if (url.startsWith("https://")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (RuntimeException ignored) { }
                }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl(PAGE);
        handleImport(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handleImport(i);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) web.evaluateJavascript("window.refreshStatus&&refreshStatus()", null);
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    /** Laman lain pun boleh membuka pautan ini, jadi pengguna mesti sahkan dahulu. */
    private void handleImport(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u == null || !"balaskomen".equals(u.getScheme())) return;
        setIntent(new Intent());
        final String json;
        final Replies r;
        try {
            json = new String(Base64.decode(u.getQueryParameter("d"), Base64.URL_SAFE), "UTF-8");
            r = Replies.parse(json);
        } catch (Exception e) {
            Toast.makeText(this, "Data tidak sah. Hantar semula dari web.", Toast.LENGTH_LONG).show();
            return;
        }
        String sample = r.replies.isEmpty() ? "" : "\n\nJawapan pertama:\n" + r.replies.get(0).text;
        new AlertDialog.Builder(this)
                .setTitle("Ganti jawapan dalam keyboard?")
                .setMessage("Data baharu ada " + r.replies.size() + " jawapan. Semua "
                        + Store.load(this).replies.size() + " jawapan sekarang akan diganti." + sample)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Ganti", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Store.save(MainActivity.this, json);
                        web.loadUrl(PAGE);
                        Toast.makeText(MainActivity.this, "Jawapan diganti", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private InputMethodManager imm() {
        return (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
    }

    private final class Bridge {
        @JavascriptInterface
        public String load() { return Store.raw(MainActivity.this); }

        @JavascriptInterface
        public boolean save(String json) {
            try {
                Replies.parse(json);
            } catch (Exception e) {
                return false;
            }
            Store.save(MainActivity.this, json);
            return true;
        }

        /** 0 = belum dihidupkan, 1 = hidup tetapi belum dipilih, 2 = sedang digunakan. */
        @JavascriptInterface
        public int status() {
            String now = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (now != null && now.startsWith(getPackageName() + "/")) return 2;
            for (InputMethodInfo m : imm().getEnabledInputMethodList())
                if (m.getPackageName().equals(getPackageName())) return 1;
            return 0;
        }

        @JavascriptInterface
        public void enableKeyboard() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() { startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); }
            });
        }

        @JavascriptInterface
        public void pickKeyboard() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() { imm().showInputMethodPicker(); }
            });
        }
    }
}
