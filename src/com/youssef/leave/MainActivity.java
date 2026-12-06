package com.youssef.leave;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** الإطار العام: شريط علوي، محتوى، وشريط تنقل سفلي. */
public class MainActivity extends Activity {
    private FrameLayout content;
    private TextView headerTitle, headerSub;
    private LinearLayout nav;
    private Screen cur;
    private String currentTab = "الرئيسية";
    static final String APP_NAME = "Leave permits for soldiers";
    private static final String[] TABS = {"الرئيسية", "الأذونات", "الخوارج", "التقويم", "المزيد"};
    private static final String[] ICONS = {"⌂", "⚑", "⇄", "▤", "☰"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        header.setBackgroundColor(Ui.PRIMARY);
        Ui.pad(header, 16, 12, 16, 12);
        LinearLayout hrow = new LinearLayout(this);
        hrow.setOrientation(LinearLayout.HORIZONTAL);
        hrow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        hrow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.emblem);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int logoSize = Ui.dp(this, 46);
        hrow.addView(logo, new LinearLayout.LayoutParams(logoSize, logoSize));
        LinearLayout hcol = new LinearLayout(this);
        hcol.setOrientation(LinearLayout.VERTICAL);
        hcol.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        headerTitle = Ui.tv(this, APP_NAME, 15, 0xFFFFFFFF, true);
        headerTitle.setSingleLine(true);
        headerTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        headerSub = Ui.tv(this, "", 11, Ui.ACCENT, false);
        hcol.addView(headerTitle);
        hcol.addView(headerSub);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlp.setMargins(0, 0, Ui.dp(this, 10), 0);
        hrow.addView(hcol, hlp);
        header.addView(hrow);
        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content = new FrameLayout(this);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        nav.setBackgroundColor(0xFFFFFFFF);
        nav.setElevation(Ui.dp(this, 8));
        for (int i = 0; i < TABS.length; i++) {
            final String tab = TABS[i];
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            Ui.pad(item, 2, 8, 2, 8);
            TextView ic = Ui.tv(this, ICONS[i], 17, Ui.MUTED, false);
            ic.setGravity(Gravity.CENTER);
            TextView lb = Ui.tv(this, tab, 10, Ui.MUTED, false);
            lb.setGravity(Gravity.CENTER);
            item.addView(ic);
            item.addView(lb);
            item.setOnClickListener(v -> go(tab));
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(nav, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33) {
            try {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 77);
            } catch (Exception ignored) { }
        }
        Notifier.schedule(this);
        go("الرئيسية");
    }

    void go(String tab) {
        currentTab = tab;
        updateNav();
        if ("الرئيسية".equals(tab)) show(new ScrDashboard(this));
        else if ("الأذونات".equals(tab)) show(new ScrPermissions(this));
        else if ("الخوارج".equals(tab)) show(new ScrExternal(this));
        else if ("التقويم".equals(tab)) show(new ScrCalendar(this));
        else showMore();
    }

    private void showMore() {
        final String[] items = {"تصاريح الإجازات", "إدارة الأفراد", "التقارير", "النسخ الاحتياطي والإعدادات"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("المزيد")
                .setItems(items, (d, w) -> {
                    if (w == 0) show(new ScrPermits(this));
                    else if (w == 1) show(new ScrPersonnel(this));
                    else if (w == 2) show(new ScrReports(this));
                    else show(new ScrSettings(this));
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void updateNav() {
        for (int i = 0; i < nav.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) nav.getChildAt(i);
            boolean on = TABS[i].equals(currentTab);
            for (int j = 0; j < item.getChildCount(); j++) {
                TextView t = (TextView) item.getChildAt(j);
                t.setTextColor(on ? Ui.PRIMARY : Ui.MUTED);
                if (on) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
            }
            item.setBackgroundColor(on ? 0xFFF4F1E6 : 0xFFFFFFFF);
        }
    }

    void show(Screen s) {
        cur = s;
        content.removeAllViews();
        View v;
        try {
            v = s.build();
        } catch (Exception e) {
            LinearLayout err = Ui.col(this);
            Ui.pad(err, 16, 16, 16, 16);
            err.addView(Ui.tv(this, "تعذر عرض الشاشة: " + e, 14, Ui.RED, false));
            v = err;
        }
        content.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        headerTitle.setText(APP_NAME);
        headerSub.setText(s.title() + " • " + DateU.fmtFull(DateU.today()));
    }

    /** إعادة بناء الشاشة الحالية بعد أي تعديل. */
    void reload() {
        if (cur != null) show(cur);
    }

    /** الانتقال إلى تبويب معين. */
    void tab(String t) { go(t); }

    @Override
    public void onBackPressed() {
        if (cur != null && cur.onBack()) return;
        if (!"الرئيسية".equals(currentTab)) {
            go("الرئيسية");
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        Export.onResult(this, req, res, data);
    }
}
