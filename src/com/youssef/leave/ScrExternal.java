package com.youssef.leave;

import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** إدارة الخوارج: أقسام مستقلة قابلة للإضافة والتعديل والحذف. */
class ScrExternal implements Screen {
    private final MainActivity a;
    private final Db db;

    ScrExternal(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
    }

    public String title() { return "الخوارج"; }

    public boolean onBack() { return false; }

    public View build() {
        final long today = DateU.today();
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);

        LinearLayout head = Ui.row(a);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        head.addView(Ui.tv(a, "أقسام الخوارج", 16, Ui.PRIMARY, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.button(a, "+ قسم جديد", true, v -> editDept(null));
        head.addView(add);
        root.addView(head);

        List<Db.Dept> depts = db.depts("external");
        if (depts.isEmpty()) {
            LinearLayout c = Ui.card(a);
            c.addView(Ui.tv(a, "لا توجد أقسام. أضف قسماً جديداً للبدء.", 13, Ui.MUTED, false));
            root.addView(c);
        }
        for (Db.Dept d : depts) {
            List<Db.Soldier> list = db.soldiersOf(d.id);
            int in = 0, lv = 0;
            for (Db.Soldier s : list) {
                if (Sched.onLeave(db, s, today)) lv++;
                else in++;
            }
            List<Db.Grp> gs = db.groups(d.id);
            StringBuilder onLeaveNow = new StringBuilder();
            for (int i = 0; i < gs.size(); i++) {
                Db.Grp g = gs.get(i);
                Window w = Rotation.windowFor(Sched.anchorOf(db, d, g), d.leaveDays, d.dutyDays, Math.max(1, gs.size()), i, today);
                if (today >= w.start && today <= w.end()) {
                    if (onLeaveNow.length() > 0) onLeaveNow.append("، ");
                    onLeaveNow.append(g.name);
                }
            }

            LinearLayout card = Ui.card(a);
            LinearLayout r1 = Ui.row(a);
            r1.setGravity(android.view.Gravity.CENTER_VERTICAL);
            r1.addView(Ui.tv(a, d.name, 16, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            r1.addView(Ui.chip(a, in + " داخل / " + lv + " إجازة", lv > 0 ? Ui.AMBER : Ui.GREEN));
            card.addView(r1);
            card.addView(Ui.tv(a, "إجازة " + d.leaveDays + " يوم • دوام " + d.dutyDays + " يوم • " + gs.size() + " مجموعات تبديل", 12, Ui.MUTED, false));
            if (onLeaveNow.length() > 0)
                card.addView(Ui.tv(a, "في إجازة الآن: " + onLeaveNow, 12, Ui.AMBER, false));
            if (d.insideTarget > 0)
                card.addView(Ui.tv(a, "المطلوب داخل الوحدة: " + d.insideTarget + " • المطلوب في الإجازة: " + d.leaveTarget, 12, Ui.MUTED, false));
            card.addView(Ui.tv(a, "إجمالي الأفراد: " + list.size(), 12, Ui.MUTED, false));

            LinearLayout btns = Ui.row(a);
            TextView open = Ui.button(a, "الأفراد والمجموعات", true, v -> a.show(new ScrDeptDetail(a, d.id, this)));
            TextView ed = Ui.button(a, "إعدادات", false, v -> editDept(d));
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p1.setMargins(0, Ui.dp(a, 8), Ui.dp(a, 4), 0);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p2.setMargins(Ui.dp(a, 4), Ui.dp(a, 8), 0, 0);
            btns.addView(open, p1);
            btns.addView(ed, p2);
            card.addView(btns);
            card.setOnClickListener(v -> a.show(new ScrDeptDetail(a, d.id, this)));
            root.addView(card);
        }
        return sc;
    }

    /** إضافة قسم جديد أو تعديل قسم قائم. */
    void editDept(final Db.Dept d) {
        LinearLayout body = Ui.col(a);
        Ui.pad(body, 16, 10, 16, 10);
        final EditText name = Ui.input(a, "اسم القسم", d == null ? "" : d.name);
        final EditText leave = Ui.number(a, "مدة الإجازة بالأيام", String.valueOf(d == null ? 15 : d.leaveDays));
        final EditText duty = Ui.number(a, "مدة الدوام بالأيام", String.valueOf(d == null ? 15 : d.dutyDays));
        final EditText inside = Ui.number(a, "المطلوب داخل الوحدة", String.valueOf(d == null ? 0 : d.insideTarget));
        final EditText leaveT = Ui.number(a, "المطلوب في الإجازة", String.valueOf(d == null ? 0 : d.leaveTarget));
        final long[] anchor = {d != null && DateU.valid(d.anchor) ? DateU.parse(d.anchor) : DateU.today()};
        final TextView anchorBtn = Ui.button(a, "بداية دورة القسم: " + DateU.fmt(anchor[0]), false, null);
        anchorBtn.setOnClickListener(v -> Ui.pickDate(a, "بداية دورة القسم", anchor[0], day -> {
            anchor[0] = day;
            anchorBtn.setText("بداية دورة القسم: " + DateU.fmt(day));
        }));
        body.addView(Ui.label(a, "الاسم"));
        body.addView(name);
        body.addView(Ui.label(a, "مدة الإجازة"));
        body.addView(leave);
        body.addView(Ui.label(a, "مدة الدوام"));
        body.addView(duty);
        body.addView(Ui.label(a, "المطلوب داخل الوحدة (0 = بدون حد)"));
        body.addView(inside);
        body.addView(Ui.label(a, "المطلوب في الإجازة (0 = بدون حد)"));
        body.addView(leaveT);
        body.addView(Ui.spacer(a, 8));
        body.addView(anchorBtn);

        Ui.formDialog(a, d == null ? "قسم جديد" : "تعديل القسم", body, "حفظ", () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { Ui.toast(a, "اكتب اسم القسم"); return false; }
            int l = ScrPermissions.parse(leave.getText().toString(), 15);
            int du = ScrPermissions.parse(duty.getText().toString(), 15);
            if (l < 1 || l > 365 || du < 0 || du > 365) { Ui.toast(a, "مدة غير صحيحة"); return false; }
            Db.Dept t = d == null ? new Db.Dept() : d;
            t.name = n;
            t.kind = "external";
            t.leaveDays = l;
            t.dutyDays = du;
            t.insideTarget = ScrPermissions.parse(inside.getText().toString(), 0);
            t.leaveTarget = ScrPermissions.parse(leaveT.getText().toString(), 0);
            t.anchor = DateU.iso(anchor[0]);
            if (d == null) db.insertDept(t);
            else db.updateDept(t);
            Notifier.schedule(a);
            a.reload();
            Ui.toast(a, "تم الحفظ");
            return true;
        }, d == null ? null : "حذف القسم", d == null ? null : () -> confirmDelete(d, null)).show();
    }

    private void confirmDelete(final Db.Dept d, final AlertDialog parent) {
        int n = db.soldierCountInDept(d.id);
        new AlertDialog.Builder(a)
                .setTitle("حذف " + d.name)
                .setMessage(n > 0
                        ? "هذا القسم يحتوي على " + n + " فرداً. لا يمكن حذفه قبل نقل الأفراد إلى قسم آخر أو حذفهم. لن يتم حذف أي بيانات."
                        : "سيتم حذف القسم ومجموعاته نهائياً. لا يمكن الرجوع بعد الحذف.")
                .setPositiveButton(n > 0 ? "حسناً" : "حذف", (x, y) -> {
                    if (n > 0) return;
                    db.deleteDept(d.id);
                    if (parent != null) parent.dismiss();
                    a.reload();
                    Ui.toast(a, "تم حذف القسم");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
