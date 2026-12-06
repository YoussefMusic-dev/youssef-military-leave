package com.youssef.leave;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * التقويم والأرقام: حسابات التواريخ بمعزل عن المنطقة الزمنية (أيام منذ 1970).
 * اليوم الأول من الإجازة هو يوم 1، وتاريخ العودة هو اليوم الذي يلي آخر يوم إجازة.
 */
class DateU {
    static final String[] DOW = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
    static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    /** رقم اليوم منذ 1970-01-01 لتاريخ ميلادي. */
    static long toEpoch(int y, int m, int d) {
        y -= (m <= 2) ? 1 : 0;
        long era = (y >= 0 ? y : y - 399) / 400;
        long yoe = y - era * 400;
        long doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    static int[] fromEpoch(long z) {
        z += 719468;
        long era = (z >= 0 ? z : z - 146096) / 146097;
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long y = yoe + era * 400;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        long d = doy - (153 * mp + 2) / 5 + 1;
        long m = mp + (mp < 10 ? 3 : -9);
        return new int[]{(int) (y + (m <= 2 ? 1 : 0)), (int) m, (int) d};
    }

    static long today() {
        Calendar c = Calendar.getInstance();
        return toEpoch(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    static String iso(long z) {
        int[] a = fromEpoch(z);
        return String.format(Locale.US, "%04d-%02d-%02d", a[0], a[1], a[2]);
    }

    static long parse(String s) {
        if (s == null) return Long.MIN_VALUE;
        s = s.trim();
        if (s.length() < 8) return Long.MIN_VALUE;
        try {
            String[] p = s.split("-");
            if (p.length < 3) return Long.MIN_VALUE;
            return toEpoch(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
        } catch (Exception e) {
            return Long.MIN_VALUE;
        }
    }

    static boolean valid(String s) { return parse(s) != Long.MIN_VALUE; }

    /** 9 ديسمبر 2026 */
    static String fmt(long z) {
        int[] a = fromEpoch(z);
        return a[2] + " " + MONTHS[a[1] - 1] + " " + a[0];
    }

    /** الأربعاء 9 ديسمبر 2026 */
    static String fmtFull(long z) { return DOW[dow(z)] + " " + fmt(z); }

    /** 09/12/2026 */
    static String fmtShort(long z) {
        int[] a = fromEpoch(z);
        return String.format(Locale.US, "%02d/%02d/%04d", a[2], a[1], a[0]);
    }

    /** 0 = الأحد ... 6 = السبت */
    static int dow(long z) { return (int) (((z + 4) % 7 + 7) % 7); }

    static String timeAr(int minutes) {
        if (minutes < 0) minutes = 0;
        int h = (minutes / 60) % 24, m = minutes % 60;
        String ap = h < 12 ? "ص" : "م";
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        return h12 + ":" + String.format(Locale.US, "%02d", m) + " " + ap;
    }

    static int year(long z) { return fromEpoch(z)[0]; }
    static int month(long z) { return fromEpoch(z)[1]; }
    static int day(long z) { return fromEpoch(z)[2]; }

    static long startOfMonth(int y, int m) { return toEpoch(y, m, 1); }

    static int daysInMonth(int y, int m) { return (int) (toEpoch(m == 12 ? y + 1 : y, m == 12 ? 1 : m + 1, 1) - toEpoch(y, m, 1)); }

    /** اسم اليوم باختصار */
    static String dowShort(long z) {
        String d = DOW[dow(z)];
        return d.length() > 3 ? d.substring(0, 3) : d;
    }
}

/** نافذة إجازة: البداية (يوم 1) وعدد الأيام. */
class Window {
    final long start;
    final int len;

    Window(long start, int len) {
        this.start = start;
        this.len = Math.max(1, len);
    }

    long end() { return start + len - 1; }

    /** تاريخ العودة = اليوم التالي لآخر يوم إجازة. */
    long ret() { return start + len; }
}

/**
 * محرك الدوران: كل مجموعة لها شريحة إجازة داخل دورة مقدارها (إجازة + دوام).
 * الشريحة تُزحزح بين المجموعات بالتساوي، فيكون عدد المجموعات في الإجازة ثابتاً
 * ولا تتداخل الإجازات إلا إذا كانت مدة الإجازة أكبر من الشريحة.
 */
class Rotation {
    static int period(int leaveDays, int dutyDays) { return Math.max(1, leaveDays + Math.max(0, dutyDays)); }

    static int stagger(int leaveDays, int dutyDays, int groups) {
        if (groups < 1) groups = 1;
        return Math.max(1, period(leaveDays, dutyDays) / groups);
    }

    /** نافذة المجموعة رقم idx التي تحتوي اليوم، أو أقرب نافذة قادمة إن كان اليوم في فترة دوام. */
    static Window windowFor(long anchor, int leaveDays, int dutyDays, int groups, int idx, long day) {
        int p = period(leaveDays, dutyDays);
        int st = stagger(leaveDays, dutyDays, groups);
        long base = anchor + (long) idx * st;
        long k = Math.floorDiv(day - base, (long) p);
        long s = base + k * p;
        int guard = 0;
        while (day > s + leaveDays - 1 && guard++ < 200) s += p;
        return new Window(s, leaveDays);
    }

    /** نافذة بإزاحة دورة محددة: 0 = الحالية/القادمة، 1 = التالية، -1 = السابقة. */
    static Window windowAt(long anchor, int leaveDays, int dutyDays, int groups, int idx, long day, int offset) {
        Window w = windowFor(anchor, leaveDays, dutyDays, groups, idx, day);
        int p = period(leaveDays, dutyDays);
        return new Window(w.start + (long) offset * p, leaveDays);
    }
}

/** حسابات الحالة والتواريخ لكل فرد اعتماداً على قاعدة البيانات. */
class Sched {
    static long permAnchor(Db db) {
        long a = DateU.parse(db.get("perm_anchor", ""));
        return a == Long.MIN_VALUE ? DateU.today() : a;
    }

    static long anchorOf(Db db, Db.Dept d, Db.Grp g) {
        if (g != null && DateU.valid(g.anchor)) return DateU.parse(g.anchor);
        if (d != null && DateU.valid(d.anchor)) return DateU.parse(d.anchor);
        return permAnchor(db);
    }

    /**
     * مرساة الفرد: تاريخ يدوي للفرد إن وُجد (تعديل فردي لا يمس المجموعة)،
     * وإلا مرساة المجموعة أو الإذن.
     */
    static long anchorFor(Db db, Db.Soldier s, Db.Dept d, Db.Grp g) {
        if (DateU.valid(s.leaveStart)) return DateU.parse(s.leaveStart);
        if (d != null && "permission".equals(d.kind)) return permAnchor(db);
        return anchorOf(db, d, g);
    }

    static int permLeave(Db db) { return Math.max(1, db.getInt("perm_leave", 10)); }

    static int permDuty(Db db) { return Math.max(0, db.getInt("perm_duty", 20)); }

    /** نافذة الفرد: مجموعة تبديل، أو إذن، أو تاريخ يدوي، أو لا شيء (داخل الوحدة دائماً). */
    static Window win(Db db, Db.Soldier s, long day) {
        Db.Dept d = db.dept(s.deptId);
        if (d == null) return null;
        if ("permission".equals(d.kind)) {
            List<Db.Dept> ps = db.depts("permission");
            int idx = 0, n = Math.max(1, ps.size());
            for (int i = 0; i < ps.size(); i++) if (ps.get(i).id == d.id) idx = i;
            return Rotation.windowFor(anchorFor(db, s, d, null), permLeave(db), permDuty(db), n, idx, day);
        }
        if (s.grpId > 0) {
            Db.Grp g = db.group(s.grpId);
            if (g == null) return null;
            List<Db.Grp> gs = db.groups(d.id);
            int idx = 0, n = Math.max(1, gs.size());
            for (int i = 0; i < gs.size(); i++) if (gs.get(i).id == g.id) idx = i;
            return Rotation.windowFor(anchorFor(db, s, d, g), d.leaveDays, d.dutyDays, n, idx, day);
        }
        if (DateU.valid(s.leaveStart)) {
            return Rotation.windowFor(DateU.parse(s.leaveStart), Math.max(1, d.leaveDays), d.dutyDays, 1, 0, day);
        }
        return null;
    }

    static Window winAt(Db db, Db.Soldier s, long day, int offset) {
        Db.Dept d = db.dept(s.deptId);
        if (d == null) return null;
        if ("permission".equals(d.kind)) {
            List<Db.Dept> ps = db.depts("permission");
            int idx = 0, n = Math.max(1, ps.size());
            for (int i = 0; i < ps.size(); i++) if (ps.get(i).id == d.id) idx = i;
            return Rotation.windowAt(anchorFor(db, s, d, null), permLeave(db), permDuty(db), n, idx, day, offset);
        }
        if (s.grpId > 0) {
            Db.Grp g = db.group(s.grpId);
            if (g == null) return null;
            List<Db.Grp> gs = db.groups(d.id);
            int idx = 0, n = Math.max(1, gs.size());
            for (int i = 0; i < gs.size(); i++) if (gs.get(i).id == g.id) idx = i;
            return Rotation.windowAt(anchorFor(db, s, d, g), d.leaveDays, d.dutyDays, n, idx, day, offset);
        }
        if (DateU.valid(s.leaveStart)) {
            return Rotation.windowAt(DateU.parse(s.leaveStart), Math.max(1, d.leaveDays), d.dutyDays, 1, 0, day, offset);
        }
        return null;
    }

    /** آخر يوم إجازة بعد أيام المنحة. */
    static long effEnd(Db.Soldier s, Window w) { return w.end() + Math.max(0, s.extra); }

    /** تاريخ العودة المتوقع بعد أيام المنحة. */
    static long effRet(Db.Soldier s, Window w) { return w.ret() + Math.max(0, s.extra); }

    static boolean onLeave(Db db, Db.Soldier s, long day) {
        if (DateU.valid(s.actualReturn) && day >= DateU.parse(s.actualReturn)) return false;
        Window w = win(db, s, day);
        if (w == null) return false;
        return day >= w.start && day <= effEnd(s, w);
    }

    static String statusText(Db db, Db.Soldier s, long day) {
        return onLeave(db, s, day) ? "في إجازة" : "داخل الوحدة";
    }

    /** وقت الخروج من الوحدة = الوقت الافتراضي ناقص ساعات الخروج المبكر. */
    static int departMinutes(Db db, Db.Soldier s) {
        int base = s.departMin > 0 ? s.departMin : db.getInt("def_depart", 600);
        return Math.max(0, base - Math.max(0, s.earlyHours) * 60);
    }
}
