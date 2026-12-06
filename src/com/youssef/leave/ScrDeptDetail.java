package com.youssef.leave;

import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** تفاصيل قسم: الأفراد، المجموعات، الدوران، والتحذيرات. */
class ScrDeptDetail implements Screen {
    private final MainActivity a;
    private final Db db;
    private final long deptId;
    private final Screen parent;

    ScrDeptDetail(MainActivity a, long deptId, Screen parent) {
        this.a = a;
        this.db = Db.get(a);
        this.deptId = deptId;
        this.parent = parent;
    }

    public String title() {
        Db.Dept d = db.dept(deptId);
        return d == null ? "قسم" : d.name;
    }

    public boolean onBack() {
        if (parent != null) {
            a.show(parent);
            return true;
        }
        return false;
    }

    public View build() {
        final long today = DateU.today();
        final Db.Dept d = db.dept(deptId);
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);
        if (d == null) {
            root.addView(Ui.tv(a, "القسم غير موجود", 14, Ui.RED, false));
            return sc;
        }
        final boolean perm = "permission".equals(d.kind);
        List<Db.Soldier> list = db.soldiersOf(d.id);
        int in = 0, lv = 0;
        for (Db.Soldier s : list) {
            if (Sched.onLeave(db, s, today)) lv++;
            else in++;
        }

        LinearLayout head = Ui.card(a);
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(Ui.tv(a, d.name, 17, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.chip(a, perm ? "إذن" : "خوارج", perm ? Ui.PURPLE : Ui.BLUE));
        head.addView(r);

        if (perm) {
            List<Db.Dept> ps = db.depts("permission");
            int idx = 0;
            for (int i = 0; i < ps.size(); i++) if (ps.get(i).id == d.id) idx = i;
            long anchor = DateU.parse(db.get("perm_anchor", ""));
            if (anchor == Long.MIN_VALUE) anchor = today;
            Window w = Rotation.windowFor(anchor, Sched.permLeave(db), Sched.permDuty(db), Math.max(1, ps.size()), idx, today);
            boolean on = today >= w.start && today <= w.end();
            head.addView(Ui.tv(a, "دورة الأذونات: إجازة " + Sched.permLeave(db) + " يوم / دوام " + Sched.permDuty(db) + " يوم", 12, Ui.MUTED, false));
            head.addView(Ui.tv(a, (on ? "في إجازة الآن: " : "الإجازة القادمة: ") + DateU.fmt(w.start) + " ← " + DateU.fmt(w.end()), 13, on ? Ui.AMBER : Ui.TEXT, true));
            head.addView(Ui.tv(a, "العودة للوحدة: " + DateU.fmt(w.ret()), 12, Ui.GREEN, false));
        } else {
            head.addView(Ui.tv(a, "إجازة " + d.leaveDays + " يوم • دوام " + d.dutyDays + " يوم", 12, Ui.MUTED, false));
        }
        head.addView(Ui.kv(a, "إجمالي الأفراد", String.valueOf(list.size())));
        head.addView(Ui.kv(a, "داخل الوحدة", String.valueOf(in)));
        head.addView(Ui.kv(a, "في إجازة", String.valueOf(lv)));
        root.addView(head);

        if (!perm && d.insideTarget > 0 && in < d.insideTarget) {
            LinearLayout warn = Ui.card(a);
            warn.setBackground(Ui.bg(0xFFFFF3E0, 14, a));
            warn.addView(Ui.tv(a, "تحذير: عدد الموجودين داخل الوحدة (" + in + ") أقل من المطلوب (" + d.insideTarget + "). راجع المجموعات أو تواريخ الإجازة.", 13, Ui.AMBER, true));
            root.addView(warn);
        }

        LinearLayout btns = Ui.row(a);
        TextView addS = Ui.button(a, "+ إضافة فرد", true, v -> SoldierForm.open(a, db, 0, d.id, a::reload));
        btns.addView(addS, Ui.weight(1));
        btns.addView(Ui.spacerH(a, 8));
        TextView edit = Ui.button(a, perm ? "إعدادات الإذن" : "إعدادات القسم", false, v -> {
            if (perm) a.show(new ScrPermissions(a));
            else new ScrExternal(a).editDept(d);
        });
        btns.addView(edit, Ui.weight(1));
        root.addView(btns);

        if (!perm) {
            root.addView(Ui.sectionTitle(a, "مجموعات التبديل"));
            final List<Db.Grp> gs = db.groups(d.id);
            if (gs.isEmpty()) {
                LinearLayout c = Ui.card(a);
                c.addView(Ui.tv(a, "لا توجد مجموعات تبديل. أضف مجموعتين على الأقل (مثل أ و ب) ليعمل التبديل بينهما تلقائياً.", 12, Ui.MUTED, false));
                root.addView(c);
            } else {
                LinearLayout chain = Ui.card(a);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < gs.size(); i++) {
                    if (i > 0) sb.append("  ←  ");
                    sb.append(gs.get(i).name);
                }
                chain.addView(Ui.tv(a, "ترتيب التبديل: " + sb, 13, Ui.PRIMARY, true));
                chain.addView(Ui.tv(a, "عند عودة مجموعة يبدأ التبديل للمجموعة التالية في نفس اليوم.", 11, Ui.MUTED, false));
                root.addView(chain);

                for (int i = 0; i < gs.size(); i++) {
                    final Db.Grp g = gs.get(i);
                    Window w = Rotation.windowFor(Sched.anchorOf(db, d, g), d.leaveDays, d.dutyDays, Math.max(1, gs.size()), i, today);
                    boolean on = today >= w.start && today <= w.end();
                    int cnt = db.countInGroup(g.id);
                    LinearLayout card = Ui.card(a);
                    LinearLayout row = Ui.row(a);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.addView(Ui.tv(a, g.name + "  (" + cnt + " فرد)", 14, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    row.addView(Ui.chip(a, on ? "في إجازة" : "داخل الوحدة", on ? Ui.AMBER : Ui.GREEN));
                    card.addView(row);
                    card.addView(Ui.tv(a, (on ? "إجازة " : "الإجازة القادمة ") + DateU.fmt(w.start) + " ← " + DateU.fmt(w.end())
                            + "  •  العودة " + DateU.fmt(w.ret()), 12, Ui.MUTED, false));
                    if (DateU.valid(g.anchor))
                        card.addView(Ui.tv(a, "تعديل يدوي لتاريخ بداية هذه المجموعة: " + DateU.fmt(DateU.parse(g.anchor)), 11, Ui.AMBER, false));
                    LinearLayout gb = Ui.row(a);
                    gb.addView(Ui.button(a, "تعديل", false, v -> editGroup(d, g, gs.size())), Ui.weight(1));
                    gb.addView(Ui.spacerH(a, 6));
                    gb.addView(Ui.button(a, "أعلى", false, v -> moveGroup(d, g, -1)), Ui.weight(1));
                    gb.addView(Ui.spacerH(a, 6));
                    gb.addView(Ui.button(a, "أسفل", false, v -> moveGroup(d, g, 1)), Ui.weight(1));
                    LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    gp.setMargins(0, Ui.dp(a, 8), 0, 0);
                    card.addView(gb, gp);
                    root.addView(card);
                }
            }
            TextView addG = Ui.button(a, "+ مجموعة تبديل جديدة", true, v -> editGroup(d, null, db.groups(d.id).size()));
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ap.setMargins(0, Ui.dp(a, 4), 0, Ui.dp(a, 4));
            root.addView(addG, ap);
        }

        root.addView(Ui.sectionTitle(a, "الأفراد (" + list.size() + ")"));
        if (list.isEmpty()) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.tv(a, "لا يوجد أفراد في هذا القسم بعد. اضغط \"إضافة فرد\".", 13, Ui.MUTED, false));
            root.addView(c);
        } else {
            for (int i = 0; i < list.size(); i++) {
                final Db.Soldier s = list.get(i);
                root.addView(soldierRow(d, s, i == 0, i == list.size() - 1));
            }
        }
        return sc;
    }

    private LinearLayout soldierRow(final Db.Dept d, final Db.Soldier s, boolean first, boolean last) {
        final long today = DateU.today();
        boolean on = Sched.onLeave(db, s, today);
        Window w = Sched.win(db, s, today);
        LinearLayout card = Ui.card(a);
        LinearLayout r = Ui.row(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        String nm = (s.leader == 1 ? "★ " : "") + s.name;
        r.addView(Ui.tv(a, nm, 15, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(Ui.chip(a, on ? "في إجازة" : "داخل الوحدة", on ? Ui.AMBER : Ui.GREEN));
        card.addView(r);
        StringBuilder sb = new StringBuilder();
        if (!s.rank.isEmpty()) sb.append(s.rank).append(" • ");
        if (!s.gov.isEmpty()) sb.append(s.gov).append(" • ");
        sb.append("خروج ").append(DateU.timeAr(Sched.departMinutes(db, s)));
        if (s.earlyHours > 0) sb.append(" (مبكر ").append(s.earlyHours).append(" س)");
        card.addView(Ui.tv(a, sb.toString(), 12, Ui.MUTED, false));
        if (w != null) {
            long baseRet = w.ret();
            long eff = Sched.effRet(s, w);
            String line = (on ? "الإجازة: " + DateU.fmt(w.start) + " ← " + DateU.fmt(Sched.effEnd(s, w))
                    : "الإجازة القادمة: " + DateU.fmt(w.start) + " ← " + DateU.fmt(Sched.effEnd(s, w)));
            card.addView(Ui.tv(a, line, 12, Ui.TEXT, false));
            if (s.extra > 0)
                card.addView(Ui.tv(a, "العودة الأصلية: " + DateU.fmt(baseRet) + "  •  بعد المنحة: " + DateU.fmt(eff), 12, Ui.AMBER, true));
            else
                card.addView(Ui.tv(a, "العودة: " + DateU.fmt(eff), 12, Ui.GREEN, false));
        }
        if (DateU.valid(s.actualReturn))
            card.addView(Ui.tv(a, "عودة فعلية مسجلة: " + DateU.fmt(DateU.parse(s.actualReturn)), 12, Ui.BLUE, false));
        if (!s.notes.isEmpty()) card.addView(Ui.tv(a, "ملاحظات: " + s.notes, 12, Ui.MUTED, false));

        LinearLayout ops = Ui.row(a);
        ops.addView(Ui.button(a, "تعديل", false, v -> SoldierForm.open(a, db, s.id, d.id, a::reload)), Ui.weight(1));
        ops.addView(Ui.spacerH(a, 6));
        TextView up = Ui.button(a, "▲", false, v -> { db.moveSeniority(s, -1); a.reload(); });
        TextView dn = Ui.button(a, "▼", false, v -> { db.moveSeniority(s, 1); a.reload(); });
        if (first) up.setAlpha(0.4f);
        if (last) dn.setAlpha(0.4f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Ui.dp(a, 48), ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.setMargins(0, Ui.dp(a, 8), 0, 0);
        ops.addView(up, sp);
        ops.addView(Ui.spacerH(a, 4));
        ops.addView(dn, new LinearLayout.LayoutParams(Ui.dp(a, 48), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        op.setMargins(0, Ui.dp(a, 8), 0, 0);
        card.addView(ops, op);
        card.setOnClickListener(v -> SoldierForm.open(a, db, s.id, d.id, a::reload));
        return card;
    }

    private void editGroup(final Db.Dept d, final Db.Grp g, int count) {
        LinearLayout body = Ui.col(a);
        Ui.pad(body, 16, 10, 16, 10);
        final EditText name = Ui.input(a, "اسم المجموعة (مثال: أ)", g == null ? nextGroupName(count) : g.name);
        final long[] anchor = {g != null && DateU.valid(g.anchor) ? DateU.parse(g.anchor) : Long.MIN_VALUE};
        final TextView btn = Ui.button(a, anchor[0] == Long.MIN_VALUE ? "بداية المجموعة: تلقائي من القسم"
                : "بداية المجموعة: " + DateU.fmt(anchor[0]), false, null);
        btn.setOnClickListener(v -> Ui.pickDate(a, "بداية إجازة المجموعة", anchor[0] == Long.MIN_VALUE ? DateU.today() : anchor[0], day -> {
            anchor[0] = day;
            btn.setText("بداية المجموعة: " + DateU.fmt(day));
        }));
        TextView reset = Ui.button(a, "إرجاع للجدول التلقائي", false, v -> {
            anchor[0] = Long.MIN_VALUE;
            btn.setText("بداية المجموعة: تلقائي من القسم");
        });
        body.addView(Ui.label(a, "اسم المجموعة"));
        body.addView(name);
        body.addView(Ui.spacer(a, 8));
        body.addView(btn);
        body.addView(reset);
        if (g != null) {
            TextView del = Ui.button(a, "حذف المجموعة", false, v -> {
                new AlertDialog.Builder(a).setTitle("حذف " + g.name)
                        .setMessage("سيتم حذف المجموعة، ويصبح أفرادها بدون مجموعة (لن يُحذف أي فرد). هل تريد المتابعة؟")
                        .setPositiveButton("حذف", (x, y) -> {
                            db.deleteGroup(g.id);
                            a.reload();
                            Ui.toast(a, "تم حذف المجموعة");
                        }).setNegativeButton("إلغاء", null).show();
            });
            body.addView(del);
        }
        Ui.formDialog(a, g == null ? "مجموعة جديدة" : "تعديل المجموعة", body, "حفظ", () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { Ui.toast(a, "اكتب اسم المجموعة"); return false; }
            final String an = anchor[0] == Long.MIN_VALUE ? null : DateU.iso(anchor[0]);
            final String warn = conflictText(d, g, n, an);
            if (warn != null) {
                new AlertDialog.Builder(a)
                        .setTitle("تحذير قبل الحفظ")
                        .setMessage(warn + "\n\nهل تريد الحفظ على أي حال؟")
                        .setPositiveButton("حفظ رغم التحذير", (x, y) -> {
                            saveGroup(d, g, n, an);
                            a.reload();
                            Ui.toast(a, "تم الحفظ مع التحذير");
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
                return false;
            }
            saveGroup(d, g, n, an);
            a.reload();
            Ui.toast(a, "تم الحفظ");
            return true;
        }).show();
    }

    private void saveGroup(Db.Dept d, Db.Grp g, String n, String an) {
        if (g == null) db.insertGroup(d.id, n, an);
        else {
            Db.Grp t = db.group(g.id);
            t.name = n;
            t.anchor = an;
            db.updateGroup(t);
        }
    }

    /** فحص التداخل ونقص الأفراد قبل الحفظ. يعود نص التحذير أو null. */
    private String conflictText(Db.Dept d, Db.Grp editing, String newName, String newAnchor) {
        List<Db.Grp> gs = db.groups(d.id);
        List<String> names = new ArrayList<>();
        List<Long> anchors = new ArrayList<>();
        for (Db.Grp g : gs) {
            boolean edit = editing != null && g.id == editing.id;
            names.add(edit ? newName : g.name);
            String an = edit ? newAnchor : g.anchor;
            anchors.add(DateU.valid(an) ? DateU.parse(an) : Sched.anchorOf(db, d, g));
        }
        if (editing == null) {
            names.add(newName);
            anchors.add(DateU.valid(newAnchor) ? DateU.parse(newAnchor) : Sched.anchorOf(db, d, null));
        }
        int n = names.size();
        if (n < 2) return null;
        long today = DateU.today();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                for (int off = 0; off < 3; off++) {
                    Window wi = Rotation.windowAt(anchors.get(i), d.leaveDays, d.dutyDays, n, i, today, off);
                    Window wj = Rotation.windowAt(anchors.get(j), d.leaveDays, d.dutyDays, n, j, today, off);
                    if (wi.start <= wj.end() && wj.start <= wi.end()) {
                        return "إجازة " + names.get(i) + " (" + DateU.fmt(wi.start) + " ← " + DateU.fmt(wi.end())
                                + ") تتداخل مع إجازة " + names.get(j) + " (" + DateU.fmt(wj.start) + " ← " + DateU.fmt(wj.end())
                                + ")، وقد يقل عدد الأفراد داخل الوحدة.";
                    }
                }
            }
        }
        if (d.insideTarget > 0) {
            int total = db.soldierCountInDept(d.id);
            int worst = 0;
            for (int day = 0; day < 60; day++) {
                long t = today + day;
                java.util.Set<Long> onLeave = new java.util.HashSet<>();
                for (int i = 0; i < n; i++) {
                    Window w = Rotation.windowFor(anchors.get(i), d.leaveDays, d.dutyDays, n, i, t);
                    if (t >= w.start && t <= w.end()) onLeave.add((long) i);
                }
                int lv = 0;
                for (Db.Soldier s : db.soldiersOf(d.id)) {
                    int idx = -1;
                    for (int i = 0; i < gs.size(); i++) if (gs.get(i).id == s.grpId) idx = i;
                    if (idx >= 0 && onLeave.contains((long) idx)) lv++;
                }
                if (lv > worst) worst = lv;
            }
            if (total - worst < d.insideTarget) {
                return "بهذا الجدول سينخفض عدد الموجودين داخل الوحدة إلى " + (total - worst)
                        + " والمطلوب " + d.insideTarget + ".";
            }
        }
        return null;
    }

    private String nextGroupName(int count) {
        String[] names = {"أ", "ب", "ج", "د", "هـ", "و", "ز", "ح"};
        if (count >= 0 && count < names.length) return names[count];
        return "مجموعة " + (count + 1);
    }

    private void moveGroup(Db.Dept d, Db.Grp g, int delta) {
        List<Db.Grp> gs = db.groups(d.id);
        int idx = -1;
        for (int i = 0; i < gs.size(); i++) if (gs.get(i).id == g.id) idx = i;
        int t = idx + delta;
        if (idx < 0 || t < 0 || t >= gs.size()) return;
        Db.Grp a1 = gs.get(idx), b1 = gs.get(t);
        int sa = a1.sort, sb = b1.sort;
        a1.sort = sb;
        b1.sort = sa;
        db.updateGroup(a1);
        db.updateGroup(b1);
        a.reload();
    }
}
