package my.balaskomen;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.widget.Toast;

/**
 * Menerima jawapan dari web atau Setempat, kemudian menutup diri supaya pengguna kembali ke tempat asal.
 * Mana-mana laman boleh membuka pautan ini, jadi pengguna ditanya dahulu, kecuali kunci "k" sama dengan
 * kunci yang pernah dipercayai dan jawapan tidak diubah dalam app ini sejak kali terakhir dihantar.
 */
public class ImportActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        final String json, key;
        final Replies next;
        try {
            Uri u = i.getData();
            json = new String(Base64.decode(u.getQueryParameter("d"), Base64.URL_SAFE), "UTF-8");
            next = Replies.parse(json);
            key = Replies.validKey(u.getQueryParameter("k"));
        } catch (Exception e) {
            toast("Data tidak sah. Hantar semula.");
            finish();
            return;
        }
        Replies now = Store.load(this);
        boolean edited = !now.signature().equals(Store.importedSignature(this));
        if (Replies.silent(key, Store.trustedKey(this), edited)) {
            apply(json, next, null);
            return;
        }
        ask(json, key, next, now, edited);
    }

    private void ask(final String json, final String key, final Replies next, Replies now, boolean edited) {
        boolean known = !key.isEmpty() && key.equals(Store.trustedKey(this));
        StringBuilder m = new StringBuilder("Data baharu ada " + next.count + " jawapan. Semua "
                + now.count + " jawapan sekarang akan diganti.\n\nPetak: ");
        for (int k = 0; k < next.tiles.size(); k++) m.append(k == 0 ? "" : ", ").append(next.tiles.get(k).name);
        if (known && edited) m.append("\n\nDitanya semula kerana jawapan pernah diubah dalam app ini.");
        else if (!key.isEmpty()) m.append("\n\nPilih Sentiasa hanya jika anda sendiri baru menghantar dari Setempat. "
                + "Selepas itu, jawapan dikemas kini tanpa ditanya lagi.");
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Ganti jawapan dalam keyboard?").setMessage(m)
                .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) { finish(); }
                })
                .setPositiveButton("Ganti", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) { apply(json, next, null); }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface d) { finish(); }
                });
        if (!key.isEmpty() && !known) b.setNeutralButton("Sentiasa", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int w) { apply(json, next, key); }
        });
        b.show();
    }

    private void apply(String json, Replies r, String trust) {
        Store.saveImport(this, json, r.signature(), trust);
        toast("Keyboard dikemas kini: " + r.count + " jawapan");
        finish();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
