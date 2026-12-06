package com.youssef.leave;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** تجميع أحداث الخروج والعودة والدوران لعرضها في اللوحة والتقويم والكشوف. */
class Events {
    static final int DEP = 0, RET = 1, ROT_PERM = 2, ROT_EXT = 3;

    static class Ev {
        long date;
        int type;
        String name;
        String sub;
        String note;
        long sid;

        Ev(long d, int t, String n, String s, String no, long id) {
            date = d;
            type = t;
            name = n;
            sub = s;
            note = no;
            sid = id;
        }
    }

    static boolean rotates(Db db, Db.Soldier s) {
        Db.Dept d = db.dept(s.deptId);
        return (d != null && "permission".equals(d.kind)) || s.grpId > 0 || DateU.valid(s.leaveStart);
    }

    /** أقرب خروج قادم للفرد (أو Long.MIN_VALUE إن كان بلا جدول). */
    static long nextDeparture(Db db, Db.Soldier s, long today) {
        Window w = Sched.win(db, s, today);
        if (w == null) return Long.MIN_VALUE;
        if (w.start >= today) return w.start;
        if (!rotates(db, s)) return Long.MIN_VALUE;
        Window nx = Sched.winAt(db, s, today, 1);
        return nx == null ? Long.MIN_VALUE : nx.start;
    }

    static List<Ev> soldierEvents(Db db, long from, long to) {
        List<Ev> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Db.Soldier s : db.soldiers()) {
            Db.Dept d = db.dept(s.deptId);
            if (d == null) continue;
            boolean rot = rotates(db, s);
            int lo = rot ? -1 : 0, hi = rot ? 2 : 0;
            for (int off = lo; off <= hi; off++) {
                Window w = Sched.winAt(db, s, from, off);
                if (w == null) break;
                long dep = w.start;
                long ret = Sched.effRet(s, w);
                if (dep >= from && dep <= to) {
                    String note = "خروج " + DateU.timeAr(Sched.departMinutes(db, s));
                    if (s.extra > 0) note += " • منحة " + s.extra + " يوم";
                    String k = s.id + ":0:" + dep;
                    if (seen.add(k)) out.add(new Ev(dep, DEP, s.name, d.name, note, s.id));
                }
                if (ret >= from && ret <= to) {
                    String note = "عودة" + (s.extra > 0 ? " • بعد المنحة" : "");
                    String k = s.id + ":1:" + ret;
                    if (seen.add(k)) out.add(new Ev(ret, RET, s.name, d.name, note, s.id));
                }
            }
        }
        sort(out);
        return out;
    }

    static List<Ev> rotationEvents(Db db, long from, long to) {
        List<Ev> out = new ArrayList<>();
        long today = DateU.today();
        for (Db.Dept d : db.depts("permission")) {
            List<Db.Dept> ps = db.depts("permission");
            int idx = 0;
            for (int i = 0; i < ps.size(); i++) if (ps.get(i).id == d.id) idx = i;
            long anchor = DateU.parse(db.get("perm_anchor", ""));
            if (anchor == Long.MIN_VALUE) anchor = today;
            for (int off = -1; off <= 3; off++) {
                Window w = Rotation.windowAt(anchor, Sched.permLeave(db), Sched.permDuty(db), Math.max(1, ps.size()), idx, from, off);
                if (w.start >= from && w.start <= to)
                    out.add(new Ev(w.start, ROT_PERM, d.name, "الأذونات", "بدء إجازة", 0));
            }
        }
        for (Db.Dept d : db.depts("external")) {
            List<Db.Grp> gs = db.groups(d.id);
            for (int i = 0; i < gs.size(); i++) {
                Db.Grp g = gs.get(i);
                long anchor = Sched.anchorOf(db, d, g);
                for (int off = -1; off <= 3; off++) {
                    Window w = Rotation.windowAt(anchor, d.leaveDays, d.dutyDays, Math.max(1, gs.size()), i, from, off);
                    if (w.start >= from && w.start <= to)
                        out.add(new Ev(w.start, ROT_EXT, g.name, d.name, "بدء إجازة مجموعة", 0));
                }
            }
        }
        sort(out);
        return out;
    }

    static void sort(List<Ev> list) {
        Collections.sort(list, new Comparator<Ev>() {
            @Override
            public int compare(Ev a, Ev b) {
                if (a.date != b.date) return Long.compare(a.date, b.date);
                if (a.type != b.type) return Integer.compare(a.type, b.type);
                return a.name.compareTo(b.name);
            }
        });
    }

    static int color(int type) {
        if (type == DEP) return Ui.RED;
        if (type == RET) return Ui.GREEN;
        if (type == ROT_PERM) return Ui.PURPLE;
        return Ui.BLUE;
    }

    static String typeLabel(int type) {
        if (type == DEP) return "خروج";
        if (type == RET) return "عودة";
        if (type == ROT_PERM) return "أذونات";
        return "خوارج";
    }
}
