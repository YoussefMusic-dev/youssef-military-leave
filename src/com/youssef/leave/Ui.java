package com.youssef.leave;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** عناصر الواجهة المشتركة: عربية بالكامل واتجاه من اليمين لليسار. */
class Ui {
    static final int PRIMARY = 0xFF1B3B2F;
    static final int DARK = 0xFF12281F;
    static final int ACCENT = 0xFFC8A24A;
    static final int BG = 0xFFF2F1EC;
    static final int CARD = 0xFFFFFFFF;
    static final int TEXT = 0xFF1F2320;
    static final int MUTED = 0xFF6E7570;
    static final int GREEN = 0xFF2E7D32;
    static final int AMBER = 0xFFEF6C00;
    static final int RED = 0xFFC62828;
    static final int BLUE = 0xFF1565C0;
    static final int PURPLE = 0xFF6A1B9A;
    static final int LINE = 0xFFE3E2DA;

    interface DateCb { void on(long epochDay); }

    interface TimeCb { void on(int minutes); }

    interface TextCb { void on(String s); }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable bg(int color, int radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static GradientDrawable bgStroke(int color, int strokeColor, int radiusDp, Context c) {
        GradientDrawable g = bg(color, radiusDp, c);
        g.setStroke(dp(c, 1), strokeColor);
        return g;
    }

    static void pad(View v, int l, int t, int r, int b) {
        v.setPadding(dp(v.getContext(), l), dp(v.getContext(), t), dp(v.getContext(), r), dp(v.getContext(), b));
    }

    static void margins(View v, int l, int t, int r, int b) {
        Context c = v.getContext();
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) v.getLayoutParams();
        if (lp == null) return;
        lp.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        v.setLayoutParams(lp);
    }

    static TextView tv(Context c, String text, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return t;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return l;
    }

    static View spacer(Context c, int h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h)));
        return v;
    }

    static View spacerH(Context c, int w) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, w), 1));
        return v;
    }

    static View flex(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.7f))));
        return v;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setBackground(bg(CARD, 14, c));
        pad(l, 14, 12, 14, 12);
        l.setElevation(dp(c, 1.5f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 5), 0, dp(c, 5));
        l.setLayoutParams(lp);
        return l;
    }

    static TextView button(Context c, String text, boolean primary, View.OnClickListener l) {
        TextView t = tv(c, text, 14, primary ? Color.WHITE : PRIMARY, true);
        t.setGravity(Gravity.CENTER);
        pad(t, 14, 11, 14, 11);
        GradientDrawable g = bg(primary ? PRIMARY : 0xFFEDEDE4, 12, c);
        if (!primary) g.setStroke(dp(c, 1), 0xFFD5D4C9);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? 0x55FFFFFF : 0x33000000), g, null));
        t.setOnClickListener(l);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    static TextView chip(Context c, String text, int color) {
        TextView t = tv(c, text, 11, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        pad(t, 8, 3, 8, 3);
        t.setBackground(bg(color, 20, c));
        return t;
    }

    static TextView sectionTitle(Context c, String text) {
        TextView t = tv(c, text, 15, PRIMARY, true);
        pad(t, 2, 14, 2, 6);
        return t;
    }

    static TextView label(Context c, String text) {
        TextView t = tv(c, text, 12, MUTED, false);
        return t;
    }

    static TextView value(Context c, String text) {
        return tv(c, text, 14, TEXT, false);
    }

    /** سطر "عنوان: قيمة" */
    static LinearLayout kv(Context c, String k, String v) {
        LinearLayout r = row(c);
        TextView a = label(c, k);
        TextView b = value(c, v);
        b.setGravity(Gravity.START);
        r.addView(a, new LinearLayout.LayoutParams(dp(c, 92), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        pad(r, 0, 3, 0, 3);
        return r;
    }

    static EditText input(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(14);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setTextDirection(View.TEXT_DIRECTION_RTL);
        e.setBackground(bgStroke(0xFFFFFFFF, 0xFFD5D4C9, 10, c));
        pad(e, 10, 8, 10, 8);
        return e;
    }

    static EditText number(Context c, String hint, String value) {
        EditText e = input(c, hint, value);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    static Spinner spinner(Context c, String[] items, int sel) {
        Spinner s = new Spinner(c);
        ArrayAdapter<String> a = new ArrayAdapter<>(c, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        if (sel >= 0 && sel < items.length) s.setSelection(sel);
        s.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        s.setBackground(bgStroke(0xFFFFFFFF, 0xFFD5D4C9, 10, c));
        pad(s, 6, 4, 6, 4);
        return s;
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }

    static AlertDialog.Builder dialog(Context c, String title) {
        AlertDialog.Builder b = new AlertDialog.Builder(c);
        b.setTitle(title);
        return b;
    }

    interface OkCb { boolean onOk(); }

    /** مربع حوار يحتوي حقولاً قابلة للتمرير؛ يعود true من onOk لإغلاقه. */
    static AlertDialog formDialog(Context c, String title, View body, String ok, final OkCb onOk) {
        return formDialog(c, title, body, ok, onOk, null, null);
    }

    static AlertDialog formDialog(Context c, String title, View body, String ok, final OkCb onOk,
                                  String neutral, final Runnable onNeutral) {
        ScrollView sc = new ScrollView(c);
        sc.addView(body);
        AlertDialog.Builder b = new AlertDialog.Builder(c);
        b.setTitle(title);
        b.setView(sc);
        b.setPositiveButton(ok, null);
        b.setNegativeButton("إلغاء", null);
        if (neutral != null) b.setNeutralButton(neutral, null);
        final AlertDialog d = b.create();
        d.setOnShowListener(x -> {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                boolean close = onOk == null || onOk.onOk();
                if (close) d.dismiss();
            });
            if (neutral != null) {
                android.widget.Button nb = d.getButton(AlertDialog.BUTTON_NEUTRAL);
                if (nb != null) nb.setOnClickListener(v -> { if (onNeutral != null) onNeutral.run(); });
            }
        });
        return d;
    }

    /** منتقي تاريخ عربي بالكامل */
    static void pickDate(final Activity a, String title, long initial, final DateCb cb) {
        if (initial == Long.MIN_VALUE || initial <= 0) initial = DateU.today();
        int[] p = DateU.fromEpoch(initial);
        LinearLayout body = col(a);
        pad(body, 16, 8, 16, 8);
        final Spinner sd = spinner(a, range(1, 31), p[2] - 1);
        final Spinner sm = spinner(a, DateU.MONTHS, p[1] - 1);
        final List<String> years = new ArrayList<>();
        for (int y = p[0] - 3; y <= p[0] + 6; y++) years.add(String.valueOf(y));
        final Spinner sy = spinner(a, years.toArray(new String[0]), 3);
        body.addView(label(a, "اليوم")); body.addView(sd);
        body.addView(label(a, "الشهر")); body.addView(sm);
        body.addView(label(a, "السنة")); body.addView(sy);
        AlertDialog.Builder b = new AlertDialog.Builder(a);
        b.setTitle(title);
        b.setView(body);
        b.setPositiveButton("تم", (dd, w) -> {
            int y = Integer.parseInt(years.get(sy.getSelectedItemPosition()));
            int m = sm.getSelectedItemPosition() + 1;
            int day = sd.getSelectedItemPosition() + 1;
            int max = DateU.daysInMonth(y, m);
            if (day > max) day = max;
            cb.on(DateU.toEpoch(y, m, day));
        });
        b.setNegativeButton("إلغاء", null);
        b.create().show();
    }

    /** منتقي وقت عربي */
    static void pickTime(final Activity a, String title, int minutes, final TimeCb cb) {
        LinearLayout body = col(a);
        pad(body, 16, 8, 16, 8);
        final String[] hours = new String[12];
        for (int i = 0; i < 12; i++) hours[i] = String.valueOf(i + 1);
        String[] mins = new String[12];
        for (int i = 0; i < 12; i++) mins[i] = String.format(java.util.Locale.US, "%02d", i * 5);
        int h12 = (minutes / 60) % 12;
        final Spinner sh = spinner(a, hours, h12 == 0 ? 11 : h12 - 1);
        int mm = (minutes % 60) / 5 * 5;
        final Spinner sm = spinner(a, mins, mm / 5);
        final Spinner sp = spinner(a, new String[]{"ص", "م"}, minutes >= 720 ? 1 : 0);
        body.addView(label(a, "الساعة")); body.addView(sh);
        body.addView(label(a, "الدقيقة")); body.addView(sm);
        body.addView(label(a, "الفترة")); body.addView(sp);
        AlertDialog.Builder b = new AlertDialog.Builder(a);
        b.setTitle(title);
        b.setView(body);
        b.setPositiveButton("تم", (dd, w) -> {
            int h = sh.getSelectedItemPosition() + 1;
            int m2 = sm.getSelectedItemPosition() * 5;
            boolean pm = sp.getSelectedItemPosition() == 1;
            int h24 = h % 12 + (pm ? 12 : 0);
            cb.on(h24 * 60 + m2);
        });
        b.setNegativeButton("إلغاء", null);
        b.create().show();
    }

    static String[] range(int from, int to) {
        String[] r = new String[to - from + 1];
        for (int i = from; i <= to; i++) r[i - from] = String.valueOf(i);
        return r;
    }

    static ScrollView scroll(Context c) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        s.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        s.setBackgroundColor(BG);
        return s;
    }

    /** بطاقة إحصائية */
    static LinearLayout statCard(Context c, String title, String value, int color) {
        LinearLayout l = col(c);
        l.setBackground(bg(CARD, 14, c));
        l.setElevation(dp(c, 1.5f));
        pad(l, 12, 10, 12, 10);
        TextView v = tv(c, value, 24, color, true);
        TextView t = tv(c, title, 12, MUTED, false);
        l.addView(v);
        l.addView(t);
        return l;
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    static boolean empty(String s) { return s == null || TextUtils.isEmpty(s.trim()); }
}
