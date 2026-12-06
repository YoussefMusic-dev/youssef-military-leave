package com.youssef.leave;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;

/** إدارة كل الأفراد: بحث وفلترة وتعديل. */
class ScrPersonnel implements Screen {
    private final MainActivity a;
    private final Db db;
    private String query = "";
    private long deptF = -1;
    private int statusF = 0;
    private int sortBy = 0;
    private LinearLayout listBox;

    ScrPersonnel(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
    }

    public String title() { return "إدارة الأفراد"; }

    public boolean onBack() { return false; }

    public View build() {
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);

        LinearLayout head = Ui.row(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(a, "الأفراد", 16, Ui.PRIMARY, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.button(a, "+ فرد جديد", true, v -> SoldierForm.open(a, db, 0, deptF > 0 ? deptF : firstDept(), a::reload)));
        root.addView(head);

        LinearLayout filters = Ui.card(a);
        final EditText search = Ui.input(a, "بحث بالاسم", query);
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                query = s.toString().trim();
                render();
            }
            public void afterTextChanged(android.text.Editable s) { }
        });
        List<Db.Dept> depts = db.depts(null);
        String[] names = new String[depts.size() + 1];
        names[0] = "كل الأقسام";
        final long[] ids = new long[depts.size() + 1];
        int sel = 0;
        for (int i = 0; i < depts.size(); i++) {
            names[i + 1] = depts.get(i).name;
            ids[i + 1] = depts.get(i).id;
            if (depts.get(i).id == deptF) sel = i + 1;
        }
        final Spinner sp = Ui.spinner(a, names, sel);
        sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                deptF = ids[pos];
                render();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });
        final Spinner st = Ui.spinner(a, new String[]{"الكل", "داخل الوحدة", "في إجازة"}, statusF);
        st.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                statusF = pos;
                render();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });
        filters.addView(Ui.label(a, "بحث"));
        filters.addView(search);
        filters.addView(Ui.label(a, "القسم"));
        filters.addView(sp);
        filters.addView(Ui.label(a, "الحالة"));
        filters.addView(st);
        final Spinner so = Ui.spinner(a, new String[]{"الأقدمية", "الاسم", "القسم", "الحالة"}, sortBy);
        so.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                sortBy = pos;
                render();
            }

            public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });
        filters.addView(Ui.label(a, "الترتيب"));
        filters.addView(so);
        root.addView(filters);

        listBox = Ui.col(a);
        root.addView(listBox);
        render();
        return sc;
    }

    private long firstDept() {
        List<Db.Dept> d = db.depts(null);
        return d.isEmpty() ? 0 : d.get(0).id;
    }

    private void render() {
        if (listBox == null) return;
        listBox.removeAllViews();
        long today = DateU.today();
        List<Db.Soldier> all = db.soldiers();
        List<Db.Soldier> pick = new java.util.ArrayList<>();
        for (Db.Soldier s : all) {
            if (deptF > 0 && s.deptId != deptF) continue;
            if (!query.isEmpty() && !s.name.contains(query) && !s.gov.contains(query)) continue;
            boolean on = Sched.onLeave(db, s, today);
            if (statusF == 1 && on) continue;
            if (statusF == 2 && !on) continue;
            pick.add(s);
        }
        java.util.Collections.sort(pick, (x, y) -> {
            if (sortBy == 1) return x.name.compareTo(y.name);
            if (sortBy == 3) {
                boolean ox = Sched.onLeave(db, x, today), oy = Sched.onLeave(db, y, today);
                if (ox != oy) return ox ? 1 : -1;
                return x.name.compareTo(y.name);
            }
            if (sortBy == 2) {
                Db.Dept dx = db.dept(x.deptId), dy = db.dept(y.deptId);
                String nx = dx == null ? "" : dx.name, ny = dy == null ? "" : dy.name;
                int c = nx.compareTo(ny);
                if (c != 0) return c;
            }
            return Integer.compare(x.seniority, y.seniority);
        });
        int shown = 0;
        for (Db.Soldier s : pick) {
            boolean on = Sched.onLeave(db, s, today);
            Db.Dept d = db.dept(s.deptId);
            Window w = Sched.win(db, s, today);
            LinearLayout card = Ui.card(a);
            LinearLayout r = Ui.row(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.addView(Ui.tv(a, (s.leader == 1 ? "★ " : "") + s.name, 15, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r.addView(Ui.chip(a, on ? "في إجازة" : "داخل الوحدة", on ? Ui.AMBER : Ui.GREEN));
            card.addView(r);
            StringBuilder sb = new StringBuilder();
            if (d != null) sb.append(d.name);
            if (!s.rank.isEmpty()) sb.append(" • ").append(s.rank);
            if (!s.gov.isEmpty()) sb.append(" • ").append(s.gov);
            card.addView(Ui.tv(a, sb.toString(), 12, Ui.MUTED, false));
            if (w != null) {
                card.addView(Ui.tv(a, "خروج " + DateU.fmt(w.start) + " (" + DateU.timeAr(Sched.departMinutes(db, s)) + ")"
                        + " • عودة " + DateU.fmt(Sched.effRet(s, w)), 12, Ui.TEXT, false));
            } else {
                card.addView(Ui.tv(a, "بدون جدول إجازة", 12, Ui.MUTED, false));
            }
            if (s.extra > 0) card.addView(Ui.tv(a, "أيام منحة: " + s.extra + " (العودة الأصلية " + DateU.fmt(Sched.win(db, s, today) == null ? today : Sched.win(db, s, today).ret()) + ")", 12, Ui.AMBER, true));
            final long sid = s.id;
            final long did = s.deptId;
            card.setOnClickListener(v -> SoldierForm.open(a, db, sid, did, a::reload));
            listBox.addView(card);
            shown++;
        }
        TextView cnt = Ui.tv(a, shown + " فرداً", 12, Ui.MUTED, false);
        Ui.pad(cnt, 4, 6, 4, 0);
        listBox.addView(cnt);
        if (shown == 0) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.tv(a, all.isEmpty() ? "لا يوجد أفراد بعد. اضغط \"+ فرد جديد\" للبدء." : "لا يوجد نتائج مطابقة للبحث.", 13, Ui.MUTED, false));
            listBox.addView(c);
        }
    }
}
