package my.balaskomen;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.HashMap;
import java.util.Map;

/** Keyboard: pilih petak app, tekan jawapan, teks masuk ke ruangan komen. */
public class ReplyKeyboard extends InputMethodService {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<String, Bitmap> icons = new HashMap<String, Bitmap>();
    /** Logo app yang dipasang. Dibaca semula hanya apabila app itu di-update. */
    private final Map<String, Phone> phone = new HashMap<String, Phone>();
    private Replies data = new Replies();
    /** Petak yang sedang dibuka, atau "" untuk semua petak. */
    private String open = "";
    private String lastInserted = "";
    private LinearLayout body;
    private ScrollView scroll;

    @Override
    public boolean onEvaluateFullscreenMode() { return false; }

    @Override
    public View onCreateInputView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(R.color.bg));
        root.setPadding(0, dp(5), 0, dp(6));

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(5), 0, dp(5), 0);
        scroll = new ScrollView(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH, dp(landscape() ? 136 : 288)));

        LinearLayout keys = new LinearLayout(this);
        keys.setPadding(dp(5), dp(6), dp(5), 0);
        keys.addView(globeKey(), keyParams(1.1f));
        addKey(keys, "Buang", "Buang jawapan yang baru dimasukkan", 1.3f, new View.OnClickListener() {
            @Override public void onClick(View v) { undo(); }
        });
        addKey(keys, "jarak", "Jarak", 2.4f, new View.OnClickListener() {
            @Override public void onClick(View v) { commit(" "); }
        });
        addKey(keys, "Urus", "Urus jawapan", 1.1f, new View.OnClickListener() {
            @Override public void onClick(View v) { openManager(); }
        });
        View del = addKey(keys, "\u232B", "Padam", 1.1f, null);
        del.setOnTouchListener(new View.OnTouchListener() {
            private final Runnable repeat = new Runnable() {
                @Override public void run() {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                    handler.postDelayed(this, 60);
                }
            };
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    v.setPressed(true);
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
                    handler.postDelayed(repeat, 400);
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    v.setPressed(false);
                    handler.removeCallbacks(repeat);
                }
                return true;
            }
        });
        // TalkBack menekan melalui klik, bukan sentuhan.
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); }
        });
        root.addView(keys);
        draw();
        return root;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        if (restarting && !data.tiles.isEmpty()) return;
        data = Store.load(this);
        icons.clear();
        for (Replies.Tile t : data.tiles) useInstalledLogo(t);
        open = "";
        lastInserted = "";
        draw();
    }

    @Override
    public void onFinishInputView(boolean finishing) {
        super.onFinishInputView(finishing);
        handler.removeCallbacksAndMessages(null);
    }

    private static final class Phone { long updated; Bitmap icon; int color; }

    private void useInstalledLogo(Replies.Tile t) {
        if (t.pkg.isEmpty()) return;
        try {
            PackageManager pm = getPackageManager();
            long updated = pm.getPackageInfo(t.pkg, 0).lastUpdateTime;
            Phone p = phone.get(t.pkg);
            if (p == null || p.updated != updated) {
                p = new Phone();
                p.updated = updated;
                p.icon = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                Drawable d = pm.getApplicationIcon(t.pkg);
                d.setBounds(0, 0, 96, 96);
                d.draw(new Canvas(p.icon));
                int[] px = new int[96 * 96];
                p.icon.getPixels(px, 0, 96, 0, 0, 96, 96);
                p.color = Replies.mainColor(px, t.color);
                phone.put(t.pkg, p);
            }
            icons.put(t.id, p.icon);
            if (!t.ownColor) t.color = p.color;
        } catch (PackageManager.NameNotFoundException e) {
            // App sudah dibuang dari telefon: kekalkan logo yang disimpan.
        }
    }

    private boolean landscape() { return getResources().getConfiguration().screenHeightDp < 480; }

    private void draw() {
        body.removeAllViews();
        Replies.Tile t = data.find(open);
        if (t == null) drawTiles(); else drawReplies(t);
        scroll.scrollTo(0, 0);
    }

    private void drawTiles() {
        int columns = landscape() ? 9 : 5;
        LinearLayout row = null;
        for (int i = 0; i < data.tiles.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                body.addView(row);
            }
            row.addView(pad(data.tiles.get(i)), cell());
        }
        // Isi baki baris supaya semua petak sama lebar.
        for (int i = data.tiles.size(); row != null && i % columns != 0; i++) row.addView(new View(this), cell());
        if (data.tiles.isEmpty()) message("Belum ada petak. Tekan Urus untuk tambah app.");
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(67), 1);
        p.setMargins(dp(2), dp(2), dp(3), dp(3));
        return p;
    }

    private View pad(final Replies.Tile t) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(6), dp(6), dp(3), dp(5));
        v.setBackground(coloured(t.color));
        v.setContentDescription(t.name);
        v.addView(logo(t, 27));
        v.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1));
        TextView name = text(t.name, 11);
        // Perkataan panjang seperti CelcomDigi dikecilkan sedikit supaya tidak terpotong.
        int longest = 0;
        for (String w : t.name.split("\\s+")) longest = Math.max(longest, w.length());
        if (longest > 8) name.setTextSize(Math.max(8.5f, 90f / longest));
        name.setTextColor(Replies.textOn(t.color));
        name.setTypeface(MEDIUM);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setLineSpacing(0, 0.88f);
        name.setIncludeFontPadding(false);
        v.addView(name);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                x.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                open = t.id;
                draw();
            }
        });
        return v;
    }

    private View logo(Replies.Tile t, int size) {
        Bitmap b = icons.get(t.id);
        int comma = t.icon.indexOf(',');
        if (b == null && comma > 0) {
            try {
                byte[] raw = Base64.decode(t.icon.substring(comma + 1), Base64.DEFAULT);
                b = BitmapFactory.decodeByteArray(raw, 0, raw.length);
                if (b != null) icons.put(t.id, b);
            } catch (IllegalArgumentException ignored) { }
        }
        if (b != null) {
            ImageView v = new ImageView(this);
            v.setImageBitmap(b);
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable round = new GradientDrawable();
            round.setCornerRadius(dp(8));
            v.setBackground(round);
            v.setClipToOutline(true);
            v.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
            return v;
        }
        String n = t.name.trim();
        TextView v = text(n.isEmpty() ? "?" : n.substring(0, n.offsetByCodePoints(0, 1)), 22);
        v.setIncludeFontPadding(false);
        v.setTextColor(Replies.textOn(t.color));
        v.setLayoutParams(new LinearLayout.LayoutParams(WRAP, dp(size)));
        return v;
    }

    private void drawReplies(Replies.Tile t) {
        int ink = Replies.textOn(t.color);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(8), 0, dp(8), 0);
        head.setMinimumHeight(dp(52));
        head.setContentDescription("Kembali ke semua petak");
        TextView back = text("\u2039", 30);
        back.setPadding(dp(4), 0, dp(14), dp(5));
        head.addView(back);
        if (!t.icon.isEmpty() || icons.containsKey(t.id)) head.addView(logo(t, 30));
        TextView name = text(t.name, 17);
        name.setTypeface(MEDIUM);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(dp(12), 0, 0, 0);
        head.addView(name);
        head.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                open = "";
                draw();
            }
        });
        body.addView(head, new LinearLayout.LayoutParams(MATCH, WRAP));
        for (final String reply : t.texts) {
            TextView v = text(reply, 15);
            v.setTextColor(ink);
            v.setMaxLines(3);
            v.setEllipsize(TextUtils.TruncateAt.END);
            v.setGravity(Gravity.CENTER_VERTICAL);
            v.setMinHeight(dp(50));
            v.setPadding(dp(14), dp(10), dp(14), dp(10));
            v.setBackground(coloured(t.color));
            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) {
                    x.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    insert(reply);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
            p.setMargins(dp(3), dp(3), dp(3), dp(3));
            body.addView(v, p);
        }
        if (t.texts.isEmpty()) message("Belum ada jawapan di sini. Tekan Urus untuk tambah.");
    }

    private void message(String s) {
        TextView t = text(s, 15);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(24), dp(40), dp(24), dp(40));
        body.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
    }

    private void insert(String reply) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        lastInserted = Replies.withGap(ic.getTextBeforeCursor(1, 0), reply);
        ic.commitText(lastInserted, 1);
    }

    private void commit(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(s, 1);
    }

    /** Padam hanya jika jawapan itu masih betul-betul sebelum kursor. */
    private void undo() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || lastInserted.isEmpty()) return;
        CharSequence before = ic.getTextBeforeCursor(lastInserted.length(), 0);
        if (before != null && lastInserted.contentEquals(before)) {
            ic.deleteSurroundingText(lastInserted.length(), 0);
            lastInserted = "";
        }
    }

    private View globeKey() {
        ImageView v = new ImageView(this);
        v.setImageResource(R.drawable.globe);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setBackground(coloured(color(R.color.hot)));
        v.setContentDescription("Tukar ke keyboard biasa. Tekan lama untuk pilih keyboard.");
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                x.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                switchBack();
            }
        });
        v.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View x) {
                imm().showInputMethodPicker();
                return true;
            }
        });
        return v;
    }

    private InputMethodManager imm() { return (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); }

    /** Id keyboard menaip yang patut dibuka, tanpa singgah ke taipan suara atau Autofill. "" jika tidak pasti. */
    private String typingKeyboard() {
        String only = "";
        int found = 0;
        for (InputMethodInfo m : imm().getEnabledInputMethodList()) {
            if (m.getPackageName().equals(getPackageName())) continue;
            boolean types = false;
            for (InputMethodSubtype t : imm().getEnabledInputMethodSubtypeList(m, true))
                if (!t.isAuxiliary() && "keyboard".equals(t.getMode())) types = true;
            if (!types) continue;
            if (m.getPackageName().equals("com.google.android.inputmethod.latin")) return m.getId();
            only = m.getId();
            found++;
        }
        return found == 1 ? only : "";
    }

    /** Terus ke keyboard menaip; jika tidak pasti yang mana, ke keyboard sebelum ini; akhir sekali tunjuk senarai. */
    @SuppressWarnings("deprecation")
    private void switchBack() {
        String id = typingKeyboard();
        if (!id.isEmpty()) {
            try {
                switchInputMethod(id);
                return;
            } catch (RuntimeException ignored) { }
        }
        IBinder token = getWindow().getWindow().getAttributes().token;
        if (!imm().switchToLastInputMethod(token) && !imm().switchToNextInputMethod(token, false))
            imm().showInputMethodPicker();
    }

    private void openManager() {
        requestHideSelf(0);
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private View addKey(LinearLayout row, String label, String description, float weight,
            final View.OnClickListener click) {
        TextView t = text(label, 15);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setContentDescription(description);
        t.setBackground(coloured(color(R.color.box)));
        if (click != null) t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                click.onClick(v);
            }
        });
        row.addView(t, keyParams(weight));
        return t;
    }

    private LinearLayout.LayoutParams keyParams(float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), weight);
        p.setMargins(dp(3), 0, dp(3), 0);
        return p;
    }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color(R.color.ink));
        return t;
    }

    /** Petak berwarna yang cerah sedikit apabila ditekan. */
    private Drawable coloured(int c) {
        int lit = Color.rgb(lift(Color.red(c)), lift(Color.green(c)), lift(Color.blue(c)));
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_pressed}, cap(lit));
        s.addState(new int[0], cap(c));
        return s;
    }

    private static int lift(int v) { return v + (255 - v) * 3 / 10; }

    private Drawable cap(int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(7));
        d.setColor(fill);
        return d;
    }

    @SuppressWarnings("deprecation")
    private int color(int id) { return getResources().getColor(id); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
