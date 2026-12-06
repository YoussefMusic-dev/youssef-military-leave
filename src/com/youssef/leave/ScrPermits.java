package com.youssef.leave;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** كشوف التصاريح: من يخرج ومن يعود خلال فترة، مع فلاتر وتصدير. */
class ScrPermits implements Screen {
    private final MainActivity a;
    private final Db db;
    private long from, to;
    private long deptFilter = -1;
    private String query = "";
    private LinearLayout listBox;

    ScrPermits(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
        long t = DateU.today();
        from = t;
        to = t + 7;
    }

    public String title() { return "تصاريح الإجازات"; }

    public boolean onBack() { return false; }

    static class Row {
        Db.Soldier s;
        Db.Dept d;
        long start, end, ret;
    }

    List<Row> rows() {
        List<Row> out = new ArrayList<>();
        for (Db.Soldier s : db.soldiers()) {
            if (deptFilter > 0 && s.deptId != deptFilter) continue;
            if (!query.isEmpty() && !s.name.contains(query)) continue;
            Db.Dept d = db.dept(s.deptId);
            if (d == null) continue;
            Window w = Sched.win(db, s, from);
            if (w == null) continue;
            if (w.start < from) w = Sched.winAt(db, s, from, 1);
            if (w == null || w.start < from || w.start > to) continue;
            Row r = new Row();
            r.s = s;
            r.d = d;
            r.start = w.start;
            r.end = Sched.effEnd(s, w);
            r.ret = Sched.effRet(s, w);
            out.add(r);
        }
        java.util.Collections.sort(out, new java.util.Comparator<Row>() {
            public int compare(Row a, Row b) {
                if (a.start != b.start) return Long.compare(a.start, b.start);
                int c = a.d.name.compareTo(b.d.name);
                if (c != 0) return c;
                return a.s.name.compareTo(b.s.name);
            }
        });
        return out;
    }

    public View build() {
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);

        LinearLayout range = Ui.card(a);
        range.addView(Ui.tv(a, "الفترة", 14, Ui.PRIMARY, true));
        range.addView(Ui.tv(a, "من " + DateU.fmtFull(from) + "  إلى  " + DateU.fmtFull(to), 13, Ui.TEXT, false));
        LinearLayout rb = Ui.row(a);
        rb.addView(Ui.button(a, "اليوم", false, v -> {
            long t = DateU.today();
            from = t;
            to = t;
            a.reload();
        }), Ui.weight(1));
        rb.addView(Ui.spacerH(a, 6));
        rb.addView(Ui.button(a, "هذا الأسبوع", false, v -> {
            long t = DateU.today();
            from = t;
            to = t + 6;
            a.reload();
        }), Ui.weight(1));
        rb.addView(Ui.spacerH(a, 6));
        rb.addView(Ui.button(a, "نطاق مخصص", false, v -> pickRange()), Ui.weight(1));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, Ui.dp(a, 8), 0, 0);
        range.addView(rb, rp);
        root.addView(range);

        LinearLayout filters = Ui.card(a);
        List<Db.Dept> depts = db.depts(null);
        String[] names = new String[depts.size() + 1];
        names[0] = "كل الأقسام والأذونات";
        int sel = 0;
        for (int i = 0; i < depts.size(); i++) {
            names[i + 1] = depts.get(i).name;
            if (depts.get(i).id == deptFilter) sel = i + 1;
        }
        final long[] ids = new long[depts.size() + 1];
        for (int i = 0; i < depts.size(); i++) ids[i + 1] = depts.get(i).id;
        final Spinner sp = Ui.spinner(a, names, sel);
        final EditText search = Ui.input(a, "بحث بالاسم", query);
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                deptFilter = ids[pos];
                render();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                query = s.toString().trim();
                render();
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
        filters.addView(Ui.label(a, "القسم"));
        filters.addView(sp);
        filters.addView(Ui.label(a, "بحث"));
        filters.addView(search);
        root.addView(filters);

        LinearLayout btns = Ui.row(a);
        btns.addView(Ui.button(a, "تصدير PDF", true, v -> exportPdf(false)), Ui.weight(1));
        btns.addView(Ui.spacerH(a, 6));
        btns.addView(Ui.button(a, "طباعة", false, v -> exportPdf(true)), Ui.weight(1));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
        root.addView(btns, bp);

        listBox = Ui.col(a);
        root.addView(listBox);
        render();
        return sc;
    }

    private void pickRange() {
        Ui.pickDate(a, "من تاريخ", from, d1 -> Ui.pickDate(a, "إلى تاريخ", to, d2 -> {
            from = Math.min(d1, d2);
            to = Math.max(d1, d2);
            a.reload();
        }));
    }

    private void render() {
        if (listBox == null) return;
        listBox.removeAllViews();
        List<Row> rs = rows();
        listBox.addView(Ui.sectionTitle(a, "الكشف (" + rs.size() + " فرداً)"));
        if (rs.isEmpty()) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.tv(a, "لا يوجد أفراد خارجون في هذه الفترة.", 13, Ui.MUTED, false));
            listBox.addView(c);
            return;
        }
        for (Row r : rs) {
            LinearLayout card = Ui.card(a);
            LinearLayout h = Ui.row(a);
            h.setGravity(Gravity.CENTER_VERTICAL);
            h.addView(Ui.tv(a, r.s.name, 15, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            h.addView(Ui.chip(a, r.d.name, "permission".equals(r.d.kind) ? Ui.PURPLE : Ui.BLUE));
            card.addView(h);
            String line1 = (r.s.rank.isEmpty() ? "" : r.s.rank + " • ")
                    + (r.s.gov.isEmpty() ? "محافظة غير محددة" : r.s.gov);
            card.addView(Ui.tv(a, line1, 12, Ui.MUTED, false));
            card.addView(Ui.tv(a, "الخروج: " + DateU.fmtFull(r.start) + " — " + DateU.timeAr(Sched.departMinutes(db, r.s)), 12, Ui.TEXT, false));
            String retLine = "العودة: " + DateU.fmt(r.ret);
            if (r.s.extra > 0) retLine += "  (بعد منحة " + r.s.extra + " يوم، الأصلية " + DateU.fmt(r.ret - r.s.extra) + ")";
            card.addView(Ui.tv(a, retLine, 12, Ui.GREEN, false));
            if (!r.s.notes.isEmpty()) card.addView(Ui.tv(a, "ملاحظات: " + r.s.notes, 12, Ui.MUTED, false));
            final long sid = r.s.id;
            card.setOnClickListener(v -> SoldierForm.open(a, db, sid, r.d.id, a::reload));
            listBox.addView(card);
        }
    }

    private void exportPdf(boolean print) {
        try {
            List<Row> rs = rows();
            if (rs.isEmpty()) {
                Ui.toast(a, "لا يوجد بيانات للتصدير");
                return;
            }
            String[] headers = {"الاسم", "القسم", "المحافظة", "تاريخ الخروج", "وقت الخروج", "تاريخ العودة", "منحة", "ملاحظات"};
            List<String[]> data = new ArrayList<>();
            for (Row r : rs) {
                data.add(new String[]{r.s.name, r.d.name, r.s.gov, DateU.fmtShort(r.start),
                        DateU.timeAr(Sched.departMinutes(db, r.s)), DateU.fmtShort(r.ret),
                        r.s.extra > 0 ? String.valueOf(r.s.extra) : "-", r.s.notes});
            }
            String sub = "كشف تصاريح من " + DateU.fmt(from) + " إلى " + DateU.fmt(to) + " — " + rs.size() + " فرداً";
            byte[] pdf = PdfR.build(a, "كشف تصاريح الإجازات", sub, headers, data,
                    new float[]{2.1f, 1.7f, 1.2f, 1.45f, 1.15f, 1.45f, 0.65f, 1.9f}, false);
            if (print) Export.print(a, "كشف التصاريح", pdf);
            else Export.save(a, "application/pdf", "Leave-permits-for-soldiers_permits_" + DateU.iso(from) + ".pdf", pdf);
        } catch (Exception e) {
            Ui.toast(a, "تعذر إنشاء الملف: " + e.getMessage());
        }
    }
}
