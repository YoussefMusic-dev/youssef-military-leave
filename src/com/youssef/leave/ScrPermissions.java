package com.youssef.leave;

import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** إدارة الأذونات الثلاثة ودورة الإجازة. */
class ScrPermissions implements Screen {
    private final MainActivity a;
    private final Db db;

    ScrPermissions(MainActivity a) {
        this.a = a;
        this.db = Db.get(a);
    }

    public String title() { return "الأذونات"; }

    public boolean onBack() { return false; }

    public View build() {
        final long today = DateU.today();
        ScrollView sc = Ui.scroll(a);
        LinearLayout root = Ui.col(a);
        Ui.pad(root, 12, 10, 12, 20);
        sc.addView(root);

        List<Db.Dept> perms = db.depts("permission");
        long anchor = permAnchor();
        int L = Sched.permLeave(db), D = Sched.permDuty(db);

        LinearLayout rot = Ui.card(a);
        rot.addView(Ui.tv(a, "دورة الأذونات", 15, Ui.PRIMARY, true));
        rot.addView(Ui.kv(a, "مدة الإجازة", L + " يوم"));
        rot.addView(Ui.kv(a, "مدة الدوام", D + " يوم"));
        rot.addView(Ui.kv(a, "بداية الدورة", DateU.fmtFull(anchor)));
        rot.addView(Ui.kv(a, "المجموعات", perms.size() + " مجموعات، واحدة في إجازة في كل وقت"));
        TextView edit = Ui.button(a, "تعديل إعدادات الدورة", false, v -> editRotation());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(a, 8), 0, 0);
        rot.addView(edit, lp);
        root.addView(rot);

        for (int i = 0; i < perms.size(); i++) {
            final Db.Dept d = perms.get(i);
            final int fi = i;
            Window w = Rotation.windowFor(anchor, L, D, Math.max(1, perms.size()), i, today);
            final boolean on = today >= w.start && today <= w.end();
            List<Db.Soldier> list = db.soldiersOf(d.id);
            String leader = "";
            for (Db.Soldier s : list) if (s.leader == 1) leader = s.name;
            if (leader.isEmpty() && !list.isEmpty()) leader = list.get(0).name;

            LinearLayout card = Ui.card(a);
            LinearLayout head = Ui.row(a);
            head.setGravity(android.view.Gravity.CENTER_VERTICAL);
            head.addView(Ui.tv(a, d.name, 16, Ui.TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(Ui.chip(a, on ? "في إجازة الآن" : "داخل الوحدة", on ? Ui.AMBER : Ui.GREEN));
            card.addView(head);

            TextView dates = Ui.tv(a, (on ? "إجازة من " + DateU.fmt(w.start) + " إلى " + DateU.fmt(w.end())
                    : "الإجازة القادمة من " + DateU.fmt(w.start) + " إلى " + DateU.fmt(w.end())), 12, Ui.TEXT, false);
            Ui.pad(dates, 0, 5, 0, 2);
            card.addView(dates);
            card.addView(Ui.tv(a, "العودة للوحدة: " + DateU.fmt(w.ret()), 12, Ui.GREEN, false));
            card.addView(Ui.tv(a, "عدد الأفراد: " + list.size() + (leader.isEmpty() ? "" : " • القائد: " + leader), 12, Ui.MUTED, false));

            LinearLayout btns = Ui.row(a);
            TextView open = Ui.button(a, "قائمة الأفراد", true, v -> a.show(new ScrDeptDetail(a, d.id, this)));
            TextView start = Ui.button(a, "ابدأ الإجازة اليوم", false, v -> startToday(d, fi));
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p1.setMargins(0, Ui.dp(a, 8), Ui.dp(a, 4), 0);
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p2.setMargins(Ui.dp(a, 4), Ui.dp(a, 8), 0, 0);
            btns.addView(open, p1);
            btns.addView(start, p2);
            card.addView(btns);
            card.setOnClickListener(v -> a.show(new ScrDeptDetail(a, d.id, this)));
            root.addView(card);
        }

        LinearLayout note = Ui.card(a);
        note.addView(Ui.tv(a, "ملاحظة", 14, Ui.PRIMARY, true));
        note.addView(Ui.tv(a, "الإذن الأول هو أول من يبدأ الإجازة عند بداية الدورة، ثم الثاني، ثم الثالث، كل 10 أيام. "
                + "الإجازة 10 أيام والدوام 20 يوماً لكل إذن، فيكون إذن واحد خارج الوحدة دائماً.", 12, Ui.MUTED, false));
        root.addView(note);
        return sc;
    }

    private long permAnchor() {
        long p = DateU.parse(db.get("perm_anchor", ""));
        return p == Long.MIN_VALUE ? DateU.today() : p;
    }

    private void startToday(final Db.Dept d, final int idx) {
        new AlertDialog.Builder(a)
                .setTitle("بدء إجازة " + d.name)
                .setMessage("سيتم ضبط بداية الدورة بحيث يبدأ " + d.name + " إجازته اليوم " + DateU.fmt(DateU.today())
                        + " وتُعاد جدولة الأذونات الثلاثة بالتتابع. هل تريد المتابعة؟")
                .setPositiveButton("نعم، ابدأ اليوم", (x, y) -> {
                    int st = Rotation.stagger(Sched.permLeave(db), Sched.permDuty(db), Math.max(1, db.depts("permission").size()));
                    long anchor = DateU.today() - (long) idx * st;
                    db.set("perm_anchor", DateU.iso(anchor));
                    a.reload();
                    Ui.toast(a, "تم ضبط بداية الدورة");
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void editRotation() {
        LinearLayout body = Ui.col(a);
        Ui.pad(body, 16, 10, 16, 10);
        final EditText leave = Ui.number(a, "مدة الإجازة بالأيام", String.valueOf(Sched.permLeave(db)));
        final EditText duty = Ui.number(a, "مدة الدوام بالأيام", String.valueOf(Sched.permDuty(db)));
        final long[] anchor = {permAnchor()};
        final TextView anchorBtn = Ui.button(a, "بداية الدورة: " + DateU.fmt(anchor[0]), false, null);
        anchorBtn.setOnClickListener(v -> Ui.pickDate(a, "بداية الدورة", anchor[0], day -> {
            anchor[0] = day;
            anchorBtn.setText("بداية الدورة: " + DateU.fmt(day));
        }));
        body.addView(Ui.label(a, "مدة الإجازة"));
        body.addView(leave);
        body.addView(Ui.label(a, "مدة الدوام"));
        body.addView(duty);
        body.addView(Ui.spacer(a, 8));
        body.addView(anchorBtn);
        Ui.formDialog(a, "إعدادات دورة الأذونات", body, "حفظ", () -> {
            int l = parse(leave.getText().toString(), Sched.permLeave(db));
            int dd = parse(duty.getText().toString(), Sched.permDuty(db));
            if (l < 1 || l > 365) { Ui.toast(a, "مدة الإجازة غير صحيحة"); return false; }
            if (dd < 0 || dd > 365) { Ui.toast(a, "مدة الدوام غير صحيحة"); return false; }
            db.set("perm_leave", String.valueOf(l));
            db.set("perm_duty", String.valueOf(dd));
            db.set("perm_anchor", DateU.iso(anchor[0]));
            Notifier.schedule(a);
            a.reload();
            Ui.toast(a, "تم الحفظ");
            return true;
        }).show();
    }

    static int parse(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }
}
