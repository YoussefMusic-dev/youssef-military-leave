package com.youssef.leave;

import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** تقويم شهري وسنوي مع أحداث الخروج والعودة والدوران. */
class ScrCalendar implements Screen {
    private final MainActivity a;
    private final Db db;
    private int y, m;
    private boolean year;

    ScrCalendar(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
        long t = DateU.today();
        y = DateU.year(t);
        m = DateU.month(t);
    }

    public String title() { return "التقويم"; }

    public boolean onBack() {
        if (year) {
            year = false;
            a.reload();
            return true;
        }
        long t = DateU.today();
        if (y != DateU.year(t) || m != DateU.month(t)) {
            y = DateU.year(t);
            m = DateU.month(t);
            a.reload();
            return true;
        }
        return false;
    }

    public View build() { return year ? yearView() : monthView(); }

    private View monthView() {
        long today = DateU.today();
        long first = DateU.startOfMonth(y, m);
        long last = first + DateU.daysInMonth(y, m) - 1;
        List<Events.Ev> evs = Events.soldierEvents(db, first, last);
        evs.addAll(Events.rotationEvents(db, first, last));
        final Map<Long, List<Events.Ev>> byDay = new HashMap<>();
        for (Events.Ev e : evs) {
            List<Events.Ev> l = byDay.get(e.date);
            if (l == null) {
                l = new ArrayList<>();
                byDay.put(e.date, l);
            }
            l.add(e);
        }

        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 10, 8, 10, 20);
        sc.addView(root);

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = Ui.button(a, "›", false, v -> { shiftMonth(-1); });
        TextView next = Ui.button(a, "‹", false, v -> { shiftMonth(1); });
        TextView title = Ui.tv(a, DateU.MONTHS[m - 1] + " " + y, 17, Ui.PRIMARY, true);
        title.setGravity(Gravity.CENTER);
        head.addView(prev, new LinearLayout.LayoutParams(Ui.dp(a, 46), ViewGroup.LayoutParams.WRAP_CONTENT));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(next, new LinearLayout.LayoutParams(Ui.dp(a, 46), ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(head);

        LinearLayout yearBtn = Ui.row(a);
        yearBtn.addView(Ui.button(a, "عرض سنوي", false, v -> { year = true; a.reload(); }), Ui.weight(1));
        yearBtn.addView(Ui.spacerH(a, 8));
        yearBtn.addView(Ui.button(a, "الشهر الحالي", false, v -> {
            long t = DateU.today();
            y = DateU.year(t);
            m = DateU.month(t);
            a.reload();
        }), Ui.weight(1));
        LinearLayout.LayoutParams yp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        yp.setMargins(0, Ui.dp(a, 6), 0, Ui.dp(a, 6));
        root.addView(yearBtn, yp);

        LinearLayout grid = Ui.col(a);
        grid.setBackground(Ui.bg(Ui.CARD, 12, a));
        Ui.pad(grid, 4, 6, 4, 6);
        LinearLayout wr = Ui.row(a);
        for (int i = 0; i < 7; i++) {
            int di = (i + 6) % 7;
            TextView t = Ui.tv(a, DateU.DOW[di], 10, Ui.MUTED, true);
            t.setGravity(Gravity.CENTER);
            wr.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        grid.addView(wr);

        int offset = (DateU.dow(first) + 1) % 7;
        int dim = DateU.daysInMonth(y, m);
        LinearLayout row = Ui.row(a);
        for (int i = 0; i < offset; i++) row.addView(cell(null, 0, null, false));
        int col = offset;
        for (int d = 1; d <= dim; d++) {
            long day = DateU.toEpoch(y, m, d);
            row.addView(cell(day, d, byDay.get(day), day == today));
            col++;
            if (col == 7) {
                grid.addView(row);
                row = Ui.row(a);
                col = 0;
            }
        }
        if (col != 0) {
            while (col < 7) {
                row.addView(cell(null, 0, null, false));
                col++;
            }
            grid.addView(row);
        }
        root.addView(grid);

        LinearLayout legend = Ui.row(a);
        legend.setGravity(Gravity.CENTER);
        legend.addView(dot(Ui.RED));
        legend.addView(Ui.tv(a, " خروج ", 9, Ui.MUTED, false));
        legend.addView(dot(Ui.GREEN));
        legend.addView(Ui.tv(a, " عودة ", 9, Ui.MUTED, false));
        legend.addView(dot(Ui.PURPLE));
        legend.addView(Ui.tv(a, " أذونات ", 9, Ui.MUTED, false));
        legend.addView(dot(Ui.BLUE));
        legend.addView(Ui.tv(a, " خوارج", 9, Ui.MUTED, false));
        Ui.pad(legend, 0, 6, 0, 4);
        root.addView(legend);

        root.addView(Ui.sectionTitle(a, "أحداث الشهر"));
        if (evs.isEmpty()) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.tv(a, "لا توجد أحداث في هذا الشهر.", 13, Ui.MUTED, false));
            root.addView(c);
        } else {
            LinearLayout card = Ui.card(a);
            long lastDate = -1;
            int shown = 0;
            for (Events.Ev e : evs) {
                if (shown++ > 80) break;
                if (e.date != lastDate) {
                    lastDate = e.date;
                    TextView day = Ui.tv(a, DateU.fmtFull(e.date), 12, Ui.PRIMARY, true);
                    Ui.pad(day, 0, 8, 0, 3);
                    card.addView(day);
                }
                card.addView(rowOf(e));
            }
            root.addView(card);
        }
        return sc;
    }

    private void shiftMonth(int d) {
        m += d;
        if (m < 1) {
            m = 12;
            y--;
        } else if (m > 12) {
            m = 1;
            y++;
        }
        a.reload();
    }

    private View dot(int color) {
        View v = new View(a);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        g.setColor(color);
        v.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(a, 6), Ui.dp(a, 6));
        v.setLayoutParams(lp);
        return v;
    }

    private View cell(final Long day, int num, List<Events.Ev> list, boolean isToday) {
        LinearLayout c = Ui.col(a);
        c.setGravity(Gravity.CENTER);
        c.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(a, 46), 1f));
        if (isToday) c.setBackground(Ui.bg(0xFFF1E7CB, 8, a));
        if (day != null) {
            TextView t = Ui.tv(a, String.valueOf(num), 13, isToday ? Ui.PRIMARY : Ui.TEXT, isToday);
            t.setGravity(Gravity.CENTER);
            c.addView(t);
            LinearLayout dots = Ui.row(a);
            dots.setGravity(Gravity.CENTER);
            boolean dep = false, ret = false, rotP = false, rotE = false;
            if (list != null) {
                for (Events.Ev e : list) {
                    if (e.type == Events.DEP) dep = true;
                    else if (e.type == Events.RET) ret = true;
                    else if (e.type == Events.ROT_PERM) rotP = true;
                    else rotE = true;
                }
            }
            if (dep) dots.addView(dot(Ui.RED));
            if (ret) dots.addView(dot(Ui.GREEN));
            if (rotP) dots.addView(dot(Ui.PURPLE));
            if (rotE) dots.addView(dot(Ui.BLUE));
            c.addView(dots);
            final long d = day;
            final List<Events.Ev> fl = list;
            c.setOnClickListener(v -> showDay(d, fl));
        }
        return c;
    }

    private void showDay(long day, List<Events.Ev> list) {
        LinearLayout body = Ui.col(a);
        Ui.pad(body, 16, 10, 16, 10);
        if (list == null || list.isEmpty()) {
            body.addView(Ui.tv(a, "لا توجد أحداث في " + DateU.fmtFull(day), 13, Ui.MUTED, false));
        } else {
            for (Events.Ev e : list) body.addView(rowOf(e));
        }
        new AlertDialog.Builder(a).setTitle(DateU.fmtFull(day)).setView(body).setPositiveButton("إغلاق", null).show();
    }

    private LinearLayout rowOf(Events.Ev e) {
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        Ui.pad(r, 0, 3, 0, 3);
        r.addView(Ui.chip(a, Events.typeLabel(e.type), Events.color(e.type)));
        r.addView(Ui.spacerH(a, 8));
        LinearLayout mid = Ui.col(a);
        mid.addView(Ui.tv(a, e.name, 13, Ui.TEXT, true));
        mid.addView(Ui.tv(a, e.sub + " • " + e.note, 11, Ui.MUTED, false));
        r.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }

    private View yearView() {
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 10, 8, 10, 20);
        sc.addView(root);
        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.button(a, "‹", false, v -> { y--; a.reload(); }), new LinearLayout.LayoutParams(Ui.dp(a, 46), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView title = Ui.tv(a, "سنة " + y, 17, Ui.PRIMARY, true);
        title.setGravity(Gravity.CENTER);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.button(a, "›", false, v -> { y++; a.reload(); }), new LinearLayout.LayoutParams(Ui.dp(a, 46), ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(head);
        root.addView(Ui.button(a, "عرض الشهر", false, v -> { year = false; a.reload(); }));

        for (int mm = 1; mm <= 12; mm++) {
            long first = DateU.startOfMonth(y, mm);
            long last = first + DateU.daysInMonth(y, mm) - 1;
            List<Events.Ev> evs = Events.soldierEvents(db, first, last);
            int dep = 0, ret = 0;
            for (Events.Ev e : evs) {
                if (e.type == Events.DEP) dep++;
                else if (e.type == Events.RET) ret++;
            }
            LinearLayout card = Ui.card(a);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.addView(Ui.tv(a, DateU.MONTHS[mm - 1] + " " + y, 15, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(Ui.chip(a, dep + " خروج", Ui.RED));
            r.addView(Ui.spacerH(a, 4));
            r.addView(Ui.chip(a, ret + " عودة", Ui.GREEN));
            card.addView(r);
            final int fm = mm;
            card.setOnClickListener(v -> { m = fm; year = false; a.reload(); });
            root.addView(card);
        }
        return sc;
    }
}
