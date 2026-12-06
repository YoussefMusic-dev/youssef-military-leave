package com.youssef.leave;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** الشاشة الرئيسية: الأعداد والأحداث القادمة. */
class ScrDashboard implements Screen {
    private final MainActivity a;
    private final Db db;

    ScrDashboard(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
    }

    public String title() { return "الرئيسية"; }

    public boolean onBack() { return false; }

    public View build() {
        long today = DateU.today();
        List<Db.Soldier> all = db.soldiers();
        int total = all.size(), onLeave = 0, soonOut = 0, soonRet = 0;
        for (Db.Soldier s : all) {
            if (Sched.onLeave(db, s, today)) {
                onLeave++;
                Window w = Sched.win(db, s, today);
                long r = Sched.effRet(s, w);
                if (r >= today && r <= today + 3) soonRet++;
            } else {
                long d = Events.nextDeparture(db, s, today);
                if (d != Long.MIN_VALUE && d >= today && d <= today + 3) soonOut++;
            }
        }
        int permCount = db.depts("permission").size();
        int extCount = db.depts("external").size();

        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);

        LinearLayout r1 = Ui.row(a);
        LinearLayout c1 = Ui.statCard(a, "إجمالي الأفراد", String.valueOf(total), Ui.PRIMARY);
        LinearLayout c2 = Ui.statCard(a, "داخل الوحدة", String.valueOf(total - onLeave), Ui.GREEN);
        r1.addView(c1, Ui.weight(1));
        r1.addView(Ui.spacerH(a, 8));
        r1.addView(c2, Ui.weight(1));
        root.addView(r1);

        LinearLayout r2 = Ui.row(a);
        LinearLayout c3 = Ui.statCard(a, "في إجازة", String.valueOf(onLeave), Ui.AMBER);
        LinearLayout c4 = Ui.statCard(a, "خروج خلال 3 أيام", String.valueOf(soonOut), Ui.RED);
        r2.addView(c3, Ui.weight(1));
        r2.addView(Ui.spacerH(a, 8));
        r2.addView(c4, Ui.weight(1));
        root.addView(r2);

        LinearLayout r3 = Ui.row(a);
        LinearLayout c5 = Ui.statCard(a, "عودة خلال 3 أيام", String.valueOf(soonRet), Ui.BLUE);
        LinearLayout c6 = Ui.statCard(a, "مجموعات الأذونات", String.valueOf(permCount), Ui.PURPLE);
        r3.addView(c5, Ui.weight(1));
        r3.addView(Ui.spacerH(a, 8));
        r3.addView(c6, Ui.weight(1));
        root.addView(r3);

        LinearLayout r4 = Ui.row(a);
        LinearLayout c7 = Ui.statCard(a, "أقسام الخوارج", String.valueOf(extCount), Ui.PRIMARY);
        r4.addView(c7, Ui.weight(1));
        r4.addView(Ui.spacerH(a, 8));
        View empty = new View(a);
        r4.addView(empty, Ui.weight(1));
        root.addView(r4);

        root.addView(Ui.sectionTitle(a, "الأذونات الآن"));
        LinearLayout permCard = Ui.card(a);
        for (Db.Dept d : db.depts("permission")) {
            Window w = Rotation.windowFor(permAnchor(), Sched.permLeave(db), Sched.permDuty(db),
                    Math.max(1, db.depts("permission").size()), indexOfPerm(d.id), today);
            boolean on = today >= w.start && today <= w.end();
            LinearLayout row = Ui.row(a);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.addView(Ui.tv(a, d.name, 14, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.chip(a, on ? "في إجازة" : "داخل الوحدة", on ? Ui.AMBER : Ui.GREEN));
            Ui.pad(row, 0, 5, 0, 5);
            permCard.addView(row);
            TextView sub = Ui.tv(a, "الإجازة: " + DateU.fmt(w.start) + " ← " + DateU.fmt(w.end()) + "  |  العودة: " + DateU.fmt(w.ret()),
                    12, Ui.MUTED, false);
            Ui.pad(sub, 0, 0, 0, 6);
            permCard.addView(sub);
        }
        root.addView(permCard);

        root.addView(Ui.sectionTitle(a, "الخوارج الآن"));
        LinearLayout extCard = Ui.card(a);
        for (Db.Dept d : db.depts("external")) {
            int in = 0, lv = 0;
            for (Db.Soldier s : db.soldiersOf(d.id)) {
                if (Sched.onLeave(db, s, today)) lv++;
                else in++;
            }
            LinearLayout row = Ui.row(a);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.addView(Ui.tv(a, d.name, 14, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.tv(a, in + " داخل • " + lv + " إجازة", 12, Ui.MUTED, false));
            Ui.pad(row, 0, 5, 0, 5);
            extCard.addView(row);
        }
        root.addView(extCard);

        root.addView(Ui.sectionTitle(a, "أحداث قادمة (30 يوماً)"));
        List<Events.Ev> evs = Events.soldierEvents(db, today, today + 30);
        if (evs.isEmpty()) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.tv(a, "لا توجد أحداث قادمة. أضف أفراداً وحدد المجموعات ليبدأ الدوران.", 13, Ui.MUTED, false));
            root.addView(c);
        } else {
            int shown = 0;
            LinearLayout card = Ui.card(a);
            long lastDate = -1;
            for (Events.Ev e : evs) {
                if (shown++ >= 40) break;
                if (e.date != lastDate) {
                    lastDate = e.date;
                    TextView day = Ui.tv(a, DateU.fmtFull(e.date), 12, Ui.PRIMARY, true);
                    Ui.pad(day, 0, 8, 0, 3);
                    card.addView(day);
                }
                card.addView(eventRow(e));
            }
            root.addView(card);
            if (evs.size() > 40) {
                TextView more = Ui.tv(a, "و " + (evs.size() - 40) + " حدثاً آخر… راجع شاشة التقويم", 12, Ui.MUTED, false);
                Ui.pad(more, 4, 6, 4, 0);
                root.addView(more);
            }
        }
        return sc;
    }

    private long permAnchor() {
        long p = DateU.parse(db.get("perm_anchor", ""));
        return p == Long.MIN_VALUE ? DateU.today() : p;
    }

    private int indexOfPerm(long id) {
        List<Db.Dept> ps = db.depts("permission");
        for (int i = 0; i < ps.size(); i++) if (ps.get(i).id == id) return i;
        return 0;
    }

    /** سطر حدث: شارة النوع، الاسم، القسم، والملاحظة. */
    private LinearLayout eventRow(Events.Ev e) {
        LinearLayout row = Ui.row(a);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        Ui.pad(row, 0, 4, 0, 4);
        row.addView(Ui.chip(a, Events.typeLabel(e.type), Events.color(e.type)));
        row.addView(Ui.spacerH(a, 8));
        LinearLayout mid = Ui.col(a);
        mid.addView(Ui.tv(a, e.name, 14, Ui.TEXT, true));
        mid.addView(Ui.tv(a, e.sub + " • " + e.note, 11, Ui.MUTED, false));
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }
}
