package com.youssef.leave;

import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** النسخ الاحتياطي والاستعادة والإعدادات. */
class ScrSettings implements Screen {
    private final MainActivity a;
    private final Db db;

    ScrSettings(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
    }

    public String title() { return "النسخ الاحتياطي والإعدادات"; }

    public boolean onBack() { return false; }

    public View build() {
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);

        LinearLayout backup = Ui.card(a);
        backup.addView(Ui.tv(a, "النسخ الاحتياطي", 15, Ui.PRIMARY, true));
        backup.addView(Ui.tv(a, "نسخة كاملة من كل البيانات (الأفراد، المجموعات، التواريخ، الملاحظات).", 12, Ui.MUTED, false));
        backup.addView(Ui.button(a, "إنشاء نسخة احتياطية", true, v -> Export.backup(a)), margin());
        backup.addView(Ui.button(a, "استعادة من نسخة", false, v -> Export.pickBackup(a)), margin());
        root.addView(backup);

        LinearLayout notif = Ui.card(a);
        notif.addView(Ui.tv(a, "التذكيرات", 15, Ui.PRIMARY, true));
        final CheckBox enabled = check("تشغيل التذكيرات", db.getInt("notif_enabled", 1) == 1);
        enabled.setOnCheckedChangeListener((b, on) -> {
            db.set("notif_enabled", on ? "1" : "0");
            Notifier.schedule(a);
        });
        notif.addView(enabled);
        notif.addView(Ui.label(a, "قبل الخروج"));
        final CheckBox d3 = check("قبل 3 أيام", has(db.get("notif_days", "3,1,0"), 3));
        final CheckBox d1 = check("قبل يوم", has(db.get("notif_days", "3,1,0"), 1));
        final CheckBox d0 = check("يوم الخروج", has(db.get("notif_days", "3,1,0"), 0));
        notif.addView(d3);
        notif.addView(d1);
        notif.addView(d0);
        notif.addView(Ui.label(a, "قبل العودة"));
        final CheckBox r1 = check("قبل يوم", has(db.get("notif_return", "1,0"), 1));
        final CheckBox r0 = check("يوم العودة", has(db.get("notif_return", "1,0"), 0));
        notif.addView(r1);
        notif.addView(r0);
        android.view.View.OnClickListener save = v -> {
            db.set("notif_days", join(d3, d1, d0));
            db.set("notif_return", join(r1, r0));
            Notifier.schedule(a);
            Ui.toast(a, "تم حفظ إعدادات التذكير");
        };
        d3.setOnClickListener(save);
        d1.setOnClickListener(save);
        d0.setOnClickListener(save);
        r1.setOnClickListener(save);
        r0.setOnClickListener(save);
        notif.addView(Ui.button(a, "وقت الفحص اليومي: " + String.format(java.util.Locale.US, "%02d:00", db.getInt("notif_hour", 8)), false,
                v -> Ui.pickTime(a, "وقت التذكير اليومي", db.getInt("notif_hour", 8) * 60, m -> {
                    db.set("notif_hour", String.valueOf(m / 60));
                    Notifier.schedule(a);
                    a.reload();
                })), margin());
        root.addView(notif);

        LinearLayout defaults = Ui.card(a);
        defaults.addView(Ui.tv(a, "الإعدادات الافتراضية", 15, Ui.PRIMARY, true));
        defaults.addView(Ui.kv(a, "وقت الخروج الافتراضي", DateU.timeAr(db.getInt("def_depart", 600))));
        defaults.addView(Ui.button(a, "تغيير وقت الخروج الافتراضي", false,
                v -> Ui.pickTime(a, "وقت الخروج الافتراضي", db.getInt("def_depart", 600), m -> {
                    db.set("def_depart", String.valueOf(m));
                    a.reload();
                })), margin());
        defaults.addView(Ui.tv(a, "الأفراد الجدد يأخذون وقت الخروج هذا تلقائياً، ويمكن تعديله لكل فرد.", 11, Ui.MUTED, false));
        root.addView(defaults);

        LinearLayout about = Ui.card(a);
        LinearLayout abRow = Ui.row(a);
        ImageView abLogo = new ImageView(a);
        abLogo.setImageResource(R.drawable.emblem);
        abLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int abSize = Ui.dp(a, 54);
        abRow.addView(abLogo, new LinearLayout.LayoutParams(abSize, abSize));
        LinearLayout abCol = new LinearLayout(a);
        abCol.setOrientation(LinearLayout.VERTICAL);
        abCol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        abCol.addView(Ui.tv(a, "عن التطبيق", 15, Ui.PRIMARY, true));
        abCol.addView(Ui.tv(a, "Leave permits for soldiers", 12, Ui.TEXT, false));
        abRow.addView(abCol, Ui.weight(1));
        about.addView(abRow);
        about.addView(Ui.tv(a, "Leave permits for soldiers — الإصدار 1.0.1", 13, Ui.TEXT, true));
        about.addView(Ui.tv(a, "يعمل بالكامل بدون إنترنت. كل البيانات محفوظة على الجهاز فقط، ولا تُرسل إلى أي مكان.", 12, Ui.MUTED, false));
        about.addView(Ui.tv(a, "الأذونات: إجازة 10 أيام ودوام 20 يوماً افتراضياً، ويمكن تغييرها من شاشة الأذونات.", 12, Ui.MUTED, false));
        root.addView(about);
        return sc;
    }

    private CheckBox check(String text, boolean on) {
        CheckBox c = new CheckBox(a);
        c.setText(text);
        c.setTextSize(13);
        c.setTextColor(Ui.TEXT);
        c.setChecked(on);
        c.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return c;
    }

    private boolean has(String csv, int v) {
        for (String p : csv.split(",")) {
            try {
                if (Integer.parseInt(p.trim()) == v) return true;
            } catch (Exception ignored) { }
        }
        return false;
    }

    private String join(CheckBox... boxes) {
        StringBuilder sb = new StringBuilder();
        int[] vals = {3, 1, 0};
        for (int i = 0; i < boxes.length && i < vals.length; i++) {
            if (boxes[i].isChecked()) {
                if (sb.length() > 0) sb.append(",");
                sb.append(vals[i]);
            }
        }
        if (sb.length() == 0) sb.append("0");
        return sb.toString();
    }

    private LinearLayout.LayoutParams margin() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(a, 6), 0, 0);
        return lp;
    }
}
