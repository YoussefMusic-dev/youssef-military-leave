package com.youssef.leave;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/** التقارير والتصدير: Excel و PDF وطباعة، كلها بدون إنترنت. */
class ScrReports implements Screen {
    private final MainActivity a;
    private final Db db;

    ScrReports(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
    }

    public String title() { return "التقارير"; }

    public boolean onBack() { return false; }

    public View build() {
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);

        LinearLayout excel = Ui.card(a);
        excel.addView(Ui.tv(a, "تصدير Excel", 15, Ui.PRIMARY, true));
        excel.addView(Ui.tv(a, "ملفات xlsx تفتح في Excel وGoogle Sheets بترتيب عربي من اليمين لليسار.", 12, Ui.MUTED, false));
        excel.addView(Ui.button(a, "قوائم الأقسام والأعداد", true, v -> deptExcel()), margin());
        excel.addView(Ui.button(a, "جدول الإجازات لكل الأفراد", false, v -> leaveExcel()), margin());
        root.addView(excel);

        LinearLayout pdf = Ui.card(a);
        pdf.addView(Ui.tv(a, "تصدير PDF", 15, Ui.PRIMARY, true));
        pdf.addView(Ui.tv(a, "تقارير جاهزة للطباعة بالعربية.", 12, Ui.MUTED, false));
        pdf.addView(Ui.button(a, "قائمة الأفراد", true, v -> personnelPdf()), margin());
        pdf.addView(Ui.button(a, "كشوف التصاريح (اليوم)", false, v -> permitsPdf()), margin());
        pdf.addView(Ui.button(a, "تقرير اليوم الكامل", false, v -> dailyPdf()), margin());
        root.addView(pdf);

        LinearLayout pr = Ui.card(a);
        pr.addView(Ui.tv(a, "طباعة", 15, Ui.PRIMARY, true));
        pr.addView(Ui.tv(a, "طباعة مباشرة عبر خدمة الطباعة في أندرويد إن وُجدت.", 12, Ui.MUTED, false));
        pr.addView(Ui.button(a, "طباعة تقرير اليوم", true, v -> printDaily()), margin());
        root.addView(pr);

        LinearLayout sum = Ui.card(a);
        sum.addView(Ui.tv(a, "ملخص سريع", 15, Ui.PRIMARY, true));
        long today = DateU.today();
        int total = db.soldiers().size(), on = 0;
        for (Db.Soldier s : db.soldiers()) if (Sched.onLeave(db, s, today)) on++;
        sum.addView(Ui.kv(a, "إجمالي الأفراد", String.valueOf(total)));
        sum.addView(Ui.kv(a, "داخل الوحدة", String.valueOf(total - on)));
        sum.addView(Ui.kv(a, "في إجازة", String.valueOf(on)));
        sum.addView(Ui.kv(a, "الأقسام", String.valueOf(db.depts("external").size())));
        sum.addView(Ui.kv(a, "الأذونات", String.valueOf(db.depts("permission").size())));
        root.addView(sum);
        return sc;
    }

    private LinearLayout.LayoutParams margin() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(a, 6), 0, 0);
        return lp;
    }

    private void deptExcel() {
        try {
            List<String[]> rows = new ArrayList<>();
            rows.add(new String[]{"القسم", "النوع", "إجمالي الأفراد", "داخل الوحدة", "في إجازة", "مدة الإجازة", "مدة الدوام", "المطلوب داخل الوحدة"});
            long today = DateU.today();
            for (Db.Dept d : db.depts(null)) {
                int in = 0, lv = 0;
                for (Db.Soldier s : db.soldiersOf(d.id)) {
                    if (Sched.onLeave(db, s, today)) lv++;
                    else in++;
                }
                rows.add(new String[]{d.name, "permission".equals(d.kind) ? "أذونات" : "خوارج",
                        String.valueOf(in + lv), String.valueOf(in), String.valueOf(lv),
                        String.valueOf(d.leaveDays), String.valueOf(d.dutyDays),
                        d.insideTarget > 0 ? String.valueOf(d.insideTarget) : "-"});
            }
            byte[] data = Xlsx.build("الأقسام", rows, new int[]{22, 12, 14, 14, 12, 12, 12, 18});
            Export.save(a, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Leave-permits-for-soldiers_departments_" + DateU.iso(today) + ".xlsx", data);
        } catch (Exception e) {
            Ui.toast(a, "تعذر إنشاء الملف: " + e.getMessage());
        }
    }

    private void leaveExcel() {
        try {
            List<String[]> rows = new ArrayList<>();
            rows.add(new String[]{"الاسم", "الرتبة", "القسم", "المحافظة", "الحالة", "بداية الإجازة", "آخر يوم إجازة", "تاريخ العودة", "أيام المنحة", "وقت الخروج", "ملاحظات"});
            long today = DateU.today();
            for (Db.Soldier s : db.soldiers()) {
                Db.Dept d = db.dept(s.deptId);
                Window w = Sched.win(db, s, today);
                rows.add(new String[]{s.name, s.rank, d == null ? "" : d.name, s.gov,
                        Sched.onLeave(db, s, today) ? "في إجازة" : "داخل الوحدة",
                        w == null ? "-" : DateU.fmtShort(w.start),
                        w == null ? "-" : DateU.fmtShort(Sched.effEnd(s, w)),
                        w == null ? "-" : DateU.fmtShort(Sched.effRet(s, w)),
                        s.extra > 0 ? String.valueOf(s.extra) : "0",
                        DateU.timeAr(Sched.departMinutes(db, s)), s.notes});
            }
            byte[] data = Xlsx.build("جدول الإجازات", rows, new int[]{24, 14, 18, 14, 12, 14, 14, 14, 10, 12, 26});
            Export.save(a, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "Leave-permits-for-soldiers_leave-schedule_" + DateU.iso(today) + ".xlsx", data);
        } catch (Exception e) {
            Ui.toast(a, "تعذر إنشاء الملف: " + e.getMessage());
        }
    }

    private void personnelPdf() {
        try {
            String[] headers = {"الاسم", "الرتبة", "القسم", "المحافظة", "الحالة", "العودة", "وقت الخروج"};
            List<String[]> data = new ArrayList<>();
            long today = DateU.today();
            for (Db.Soldier s : db.soldiers()) {
                Db.Dept d = db.dept(s.deptId);
                Window w = Sched.win(db, s, today);
                data.add(new String[]{s.name, s.rank, d == null ? "" : d.name, s.gov,
                        Sched.onLeave(db, s, today) ? "في إجازة" : "داخل",
                        w == null ? "-" : DateU.fmtShort(Sched.effRet(s, w)),
                        DateU.timeAr(Sched.departMinutes(db, s))});
            }
            byte[] pdf = PdfR.build(a, "قائمة الأفراد", db.soldiers().size() + " فرداً — " + DateU.fmt(today),
                    headers, data, new float[]{2.4f, 1.4f, 2f, 1.4f, 1.2f, 1.3f, 1.2f}, false);
            Export.save(a, "application/pdf", "Leave-permits-for-soldiers_personnel_" + DateU.iso(today) + ".pdf", pdf);
        } catch (Exception e) {
            Ui.toast(a, "تعذر إنشاء الملف: " + e.getMessage());
        }
    }

    private void permitsPdf() {
        try {
            String[] headers = {"الاسم", "القسم", "المحافظة", "تاريخ الخروج", "وقت الخروج", "تاريخ العودة", "منحة", "ملاحظات"};
            List<String[]> data = new ArrayList<>();
            long today = DateU.today();
            for (Db.Soldier s : db.soldiers()) {
                Db.Dept d = db.dept(s.deptId);
                Window w = Sched.win(db, s, today);
                if (w == null) continue;
                long start = w.start >= today ? w.start : Sched.winAt(db, s, today, 1).start;
                if (start != today) continue;
                data.add(new String[]{s.name, d == null ? "" : d.name, s.gov, DateU.fmtShort(start),
                        DateU.timeAr(Sched.departMinutes(db, s)), DateU.fmtShort(Sched.effRet(s, w)),
                        s.extra > 0 ? String.valueOf(s.extra) : "-", s.notes});
            }
            byte[] pdf = PdfR.build(a, "كشف تصاريح اليوم", DateU.fmtFull(today) + " — " + data.size() + " فرداً",
                    headers, data, new float[]{2.1f, 1.7f, 1.2f, 1.45f, 1.15f, 1.45f, 0.65f, 1.9f}, false);
            Export.save(a, "application/pdf", "Leave-permits-for-soldiers_permits-today_" + DateU.iso(today) + ".pdf", pdf);
        } catch (Exception e) {
            Ui.toast(a, "تعذر إنشاء الملف: " + e.getMessage());
        }
    }

    private List<String> dailyLines() {
        long today = DateU.today();
        List<String> lines = new ArrayList<>();
        lines.add("#تقرير " + DateU.fmtFull(today));
        int total = db.soldiers().size(), on = 0;
        for (Db.Soldier s : db.soldiers()) if (Sched.onLeave(db, s, today)) on++;
        lines.add("إجمالي الأفراد: " + total + "   |   داخل الوحدة: " + (total - on) + "   |   في إجازة: " + on);
        lines.add("#في إجازة اليوم");
        boolean any = false;
        for (Db.Soldier s : db.soldiers()) {
            if (!Sched.onLeave(db, s, today)) continue;
            Db.Dept d = db.dept(s.deptId);
            Window w = Sched.win(db, s, today);
            lines.add("• " + s.name + " — " + (d == null ? "" : d.name) + " — حتى " + DateU.fmt(Sched.effEnd(s, w))
                    + " (عودة " + DateU.fmt(Sched.effRet(s, w)) + ")");
            any = true;
        }
        if (!any) lines.add("لا يوجد أحد في إجازة اليوم.");
        lines.add("#يخرجون اليوم");
        any = false;
        for (Db.Soldier s : db.soldiers()) {
            Window w = Sched.win(db, s, today);
            if (w == null) continue;
            long start = w.start >= today ? w.start : Sched.winAt(db, s, today, 1).start;
            if (start != today) continue;
            Db.Dept d = db.dept(s.deptId);
            lines.add("• " + s.name + " — " + (d == null ? "" : d.name) + " — الخروج " + DateU.timeAr(Sched.departMinutes(db, s))
                    + (s.gov.isEmpty() ? "" : " — " + s.gov));
            any = true;
        }
        if (!any) lines.add("لا يوجد خروج اليوم.");
        lines.add("#يعودون اليوم");
        any = false;
        for (Db.Soldier s : db.soldiers()) {
            Window w = Sched.win(db, s, today);
            if (w == null) continue;
            if (Sched.effRet(s, w) != today) continue;
            Db.Dept d = db.dept(s.deptId);
            lines.add("• " + s.name + " — " + (d == null ? "" : d.name) + (s.extra > 0 ? " (منحة " + s.extra + " يوم)" : ""));
            any = true;
        }
        if (!any) lines.add("لا يوجد عودة اليوم.");
        lines.add("#أعداد الأقسام");
        for (Db.Dept d : db.depts("external")) {
            int in = 0, lv = 0;
            for (Db.Soldier s : db.soldiersOf(d.id)) {
                if (Sched.onLeave(db, s, today)) lv++;
                else in++;
            }
            lines.add("• " + d.name + ": " + in + " داخل / " + lv + " إجازة");
        }
        return lines;
    }

    private void dailyPdf() {
        try {
            byte[] pdf = PdfR.simple(a, "تقرير اليوم", "تقرير يومي — الأقسام والورديات والإجازات", dailyLines());
            Export.save(a, "application/pdf", "Leave-permits-for-soldiers_daily-report_" + DateU.iso(DateU.today()) + ".pdf", pdf);
        } catch (Exception e) {
            Ui.toast(a, "تعذر إنشاء الملف: " + e.getMessage());
        }
    }

    private void printDaily() {
        try {
            byte[] pdf = PdfR.simple(a, "تقرير اليوم", "تقرير يومي — الأقسام والورديات والإجازات", dailyLines());
            Export.print(a, "تقرير اليوم", pdf);
        } catch (Exception e) {
            Ui.toast(a, "تعذر الطباعة: " + e.getMessage());
        }
    }
}
