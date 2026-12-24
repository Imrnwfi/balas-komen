package my.balaskomen;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/** Keyboard: pilih app, pilih kategori, tekan jawapan, teks masuk ke ruangan komen. */
public class ReplyKeyboard extends InputMethodService {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Replies data = new Replies();
    private String app = "", cat = "", lastPkg = "", lastInserted = "";
    private LinearLayout appRow, catRow, list;
    private ScrollView listScroll;

    @Override
    public boolean onEvaluateFullscreenMode() { return false; }

    @Override
    public View onCreateInputView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(R.color.tray));
        root.setPadding(0, 0, 0, dp(6));

        appRow = new LinearLayout(this);
        HorizontalScrollView apps = strip(appRow);
        apps.setBackgroundColor(color(R.color.cover));
        apps.setPadding(0, dp(6), 0, 0);
        root.addView(apps);
        catRow = new LinearLayout(this);
        HorizontalScrollView cats = strip(catRow);
        cats.setBackgroundColor(color(R.color.paper));
        root.addView(cats);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackgroundColor(color(R.color.paper));
        listScroll = new ScrollView(this);
        listScroll.setBackgroundColor(color(R.color.paper));
        listScroll.addView(list);
        boolean wide = getResources().getConfiguration().screenHeightDp < 480;
        root.addView(listScroll, new LinearLayout.LayoutParams(MATCH, dp(wide ? 92 : 212)));

        LinearLayout keys = new LinearLayout(this);
        keys.setPadding(dp(5), dp(6), dp(5), 0);
        addKey(keys, "ABC", "Tukar ke keyboard biasa", 1.1f, new View.OnClickListener() {
            @Override public void onClick(View v) { switchBack(); }
        });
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
        if (restarting && !data.apps.isEmpty()) return;
        data = Store.load(this);
        String pkg = info.packageName == null ? "" : info.packageName;
        if (!pkg.equals(lastPkg)) {
            lastPkg = pkg;
            app = data.appFor(pkg);
        }
        lastInserted = "";
        if (!hasApp(app)) app = "";
        if (!hasCat(cat)) cat = "";
        draw();
    }

    @Override
    public void onFinishInputView(boolean finishing) {
        super.onFinishInputView(finishing);
        handler.removeCallbacksAndMessages(null);
    }

    private boolean hasApp(String id) {
        for (Replies.App a : data.apps) if (a.id.equals(id)) return true;
        return false;
    }

    private boolean hasCat(String id) {
        for (Replies.Cat c : data.cats) if (c.id.equals(id)) return true;
        return false;
    }

    private void draw() {
        appRow.removeAllViews();
        addTab(appRow, "Semua app", "", true);
        for (Replies.App a : data.apps) addTab(appRow, a.name, a.id, true);
        catRow.removeAllViews();
        addTab(catRow, "Semua", "", false);
        for (Replies.Cat c : data.cats) addTab(catRow, c.name, c.id, false);

        list.removeAllViews();
        List<Replies.Reply> found = data.filter(app, cat);
        for (final Replies.Reply r : found) {
            TextView t = text(r.text, 15);
            t.setMaxLines(3);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setMinHeight(dp(48));
            t.setPadding(dp(16), dp(10), dp(16), dp(10));
            t.setBackground(pressable(new ColorDrawable(color(R.color.paper)), new ColorDrawable(color(R.color.pressed))));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    insert(r.text);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
            View rule = new View(this);
            rule.setBackgroundColor(color(R.color.rule));
            list.addView(rule, new LinearLayout.LayoutParams(MATCH, Math.max(1, dp(1))));
            list.addView(t, p);
        }
        if (found.isEmpty()) {
            TextView t = text("Tiada jawapan di sini. Tekan Urus untuk tambah.", 15);
            t.setTextColor(color(R.color.muted));
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(16), dp(28), dp(16), dp(28));
            list.addView(t, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        listScroll.scrollTo(0, 0);
    }

    private void addTab(LinearLayout row, String label, final String id, final boolean isApp) {
        final boolean on = id.equals(isApp ? app : cat);
        final TextView t = text(label, 14);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(42));
        t.setPadding(dp(14), 0, dp(14), 0);
        t.setSelected(on);
        if (on) t.setTypeface(Typeface.DEFAULT_BOLD);
        if (isApp) {
            GradientDrawable bg = new GradientDrawable();
            float r = dp(5);
            bg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
            bg.setColor(on ? color(R.color.paper) : 0);
            t.setBackground(bg);
            t.setTextColor(color(on ? R.color.ink : R.color.on_cover));
        } else {
            t.setTextColor(color(on ? R.color.ink : R.color.muted));
            if (on) {
                LayerDrawable line = new LayerDrawable(new Drawable[] {
                        new ColorDrawable(color(R.color.ink)), new ColorDrawable(color(R.color.paper))});
                line.setLayerInset(1, 0, 0, 0, dp(3));
                t.setBackground(line);
                t.setPadding(dp(14), 0, dp(14), 0);
            }
        }
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (isApp) app = id; else cat = id;
                draw();
            }
        });
        row.addView(t);
        if (on) row.post(new Runnable() {
            @Override public void run() {
                View parent = (View) t.getParent();
                if (parent == null) return;
                HorizontalScrollView s = (HorizontalScrollView) parent.getParent();
                if (s != null) s.scrollTo(t.getLeft() - (s.getWidth() - t.getWidth()) / 2, 0);
            }
        });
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

    @SuppressWarnings("deprecation")
    private void switchBack() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        IBinder token = getWindow().getWindow().getAttributes().token;
        if (!imm.switchToLastInputMethod(token)) imm.showInputMethodPicker();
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
        t.setBackground(keycap(color(R.color.key)));
        if (click != null) t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                click.onClick(v);
            }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), weight);
        p.setMargins(dp(3), 0, dp(3), 0);
        row.addView(t, p);
        return t;
    }

    private HorizontalScrollView strip(LinearLayout row) {
        row.setPadding(dp(6), 0, dp(6), 0);
        HorizontalScrollView s = new HorizontalScrollView(this);
        s.setHorizontalScrollBarEnabled(false);
        s.addView(row);
        return s;
    }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color(R.color.ink));
        return t;
    }

    private Drawable keycap(int fill) { return pressable(cap(fill), cap(color(R.color.pressed))); }

    private static Drawable pressable(Drawable normal, Drawable pressed) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_pressed}, pressed);
        s.addState(new int[0], normal);
        return s;
    }

    private Drawable cap(int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(5));
        d.setColor(fill);
        return d;
    }

    @SuppressWarnings("deprecation")
    private int color(int id) { return getResources().getColor(id); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
