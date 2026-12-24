package my.balaskomen;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Memaparkan laman pengurus yang sama seperti web, terus dari dalam app. */
public class MainActivity extends Activity {
    private static final String PAGE = "file:///android_asset/index.html";
    private WebView web;
    private ValueCallback<Uri[]> picking;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(getResources().getColor(R.color.bg));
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
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (picking != null) picking.onReceiveValue(null);
                picking = cb;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1);
                } catch (RuntimeException e) {
                    picking = null;
                    return false;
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
    protected void onActivityResult(int request, int result, Intent i) {
        super.onActivityResult(request, result, i);
        if (picking == null) return;
        Uri u = result == RESULT_OK && i != null ? i.getData() : null;
        picking.onReceiveValue(u == null ? null : new Uri[] {u});
        picking = null;
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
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
        StringBuilder sample = new StringBuilder("\n\nPetak: ");
        for (int k = 0; k < r.tiles.size(); k++) sample.append(k == 0 ? "" : ", ").append(r.tiles.get(k).name);
        new AlertDialog.Builder(this)
                .setTitle("Ganti jawapan dalam keyboard?")
                .setMessage("Data baharu ada " + r.count + " jawapan. Semua "
                        + Store.load(this).count + " jawapan sekarang akan diganti." + sample)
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

        /** App yang ada ikon di skrin utama: [{name, pkg}]. */
        @JavascriptInterface
        public String apps() {
            PackageManager pm = getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            TreeMap<String, String> found = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
            for (ResolveInfo x : pm.queryIntentActivities(q, 0)) {
                String pkg = x.activityInfo.packageName;
                if (!pkg.equals(getPackageName())) found.put(x.loadLabel(pm).toString(), pkg);
            }
            JSONArray out = new JSONArray();
            try {
                for (Map.Entry<String, String> e : found.entrySet())
                    out.put(new JSONObject().put("name", e.getKey()).put("pkg", e.getValue()));
            } catch (JSONException e) {
                return "[]";
            }
            return out.toString();
        }

        @JavascriptInterface
        public String icon(String pkg) {
            Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            try {
                Drawable d = getPackageManager().getApplicationIcon(pkg);
                d.setBounds(0, 0, 96, 96);
                d.draw(new Canvas(b));
            } catch (PackageManager.NameNotFoundException e) {
                return "";
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            return "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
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
