package com.youssef.leave;

import android.app.AlertDialog;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.List;

/** إضافة وتعديل فرد بكل بياناته. */
class SoldierForm {
    static final String[] GOVS = {
            "غير محددة", "القاهرة", "الجيزة", "الإسكندرية", "القليوبية", "الشرقية", "الدقهلية", "المنوفية",
            "الغربية", "كفر الشيخ", "البحيرة", "دمياط", "بورسعيد", "الإسماعيلية", "السويس", "شمال سيناء",
            "جنوب سيناء", "الفيوم", "بني سويف", "المنيا", "أسيوط", "سوهاج", "قنا", "الأقصر", "أسوان",
            "البحر الأحمر", "الوادي الجديد", "مطروح", "أخرى"
    };

    static void open(final MainActivity a, final Db db, final long id, final long presetDept, final Runnable after) {
        final Db.Soldier s = id > 0 ? db.soldier(id) : new Db.Soldier();
        if (s == null) return;
        final boolean isNew = id <= 0;
        if (isNew) {
            s.deptId = presetDept;
            s.departMin = db.getInt("def_depart", 600);
        }

        LinearLayout body = Ui.col(a);
        Ui.pad(body, 16, 10, 16, 12);

        final EditText name = Ui.input(a, "الاسم الكامل", s.name);
        final EditText rank = Ui.input(a, "الرتبة / الأقدمية (مثال: عريف)", s.rank);
        body.addView(Ui.label(a, "الاسم *"));
        body.addView(name);
        body.addView(Ui.label(a, "الرتبة أو الأقدمية"));
        body.addView(rank);

        // القسم
        final List<Db.Dept> depts = db.depts(null);
        final long[] deptIds = new long[depts.size()];
        String[] deptNames = new String[depts.size()];
        int deptSel = 0;
        for (int i = 0; i < depts.size(); i++) {
            Db.Dept d = depts.get(i);
            deptIds[i] = d.id;
            deptNames[i] = d.name + ("permission".equals(d.kind) ? " (أذونات)" : " (خوارج)");
            if (d.id == s.deptId) deptSel = i;
        }
        final Spinner deptSpin = Ui.spinner(a, deptNames, deptSel);
        body.addView(Ui.label(a, "القسم أو الإذن *"));
        body.addView(deptSpin);

        // المجموعة (تتغير بحسب القسم)
        final LinearLayout groupBox = Ui.col(a);
        final long[] selGroup = {s.grpId};
        body.addView(Ui.label(a, "مجموعة التبديل"));
        body.addView(groupBox);
        final Runnable rebuildGroups = () -> {
            groupBox.removeAllViews();
            int pos = deptSpin.getSelectedItemPosition();
            long deptId = pos >= 0 && pos < deptIds.length ? deptIds[pos] : 0;
            List<Db.Grp> gs = db.groups(deptId);
            String[] items = new String[gs.size() + 1];
            items[0] = "بدون مجموعة";
            int sel = 0;
            for (int i = 0; i < gs.size(); i++) {
                items[i + 1] = gs.get(i).name;
                if (gs.get(i).id == selGroup[0]) sel = i + 1;
            }
            final Spinner sp = Ui.spinner(a, items, sel);
            sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                public void onItemSelected(AdapterView<?> p, android.view.View v, int position, long iid) {
                    selGroup[0] = position == 0 ? 0 : db.groups(deptIds[deptSpin.getSelectedItemPosition()]).get(position - 1).id;
                }

                public void onNothingSelected(AdapterView<?> p) { }
            });
            groupBox.addView(sp);
        };
        deptSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, android.view.View v, int position, long iid) {
                rebuildGroups.run();
            }

            public void onNothingSelected(AdapterView<?> p) { }
        });
        rebuildGroups.run();

        // المحافظة
        int govSel = 0;
        for (int i = 0; i < GOVS.length; i++) if (GOVS[i].equals(s.gov)) govSel = i;
        final Spinner gov = Ui.spinner(a, GOVS, govSel);
        body.addView(Ui.label(a, "المحافظة"));
        body.addView(gov);

        // رئيس المجموعة
        final CheckBox leader = new CheckBox(a);
        leader.setText("رئيس المجموعة / القائد (يظهر أول القائمة)");
        leader.setTextSize(13);
        leader.setTextColor(Ui.TEXT);
        leader.setChecked(s.leader == 1);
        leader.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        Ui.pad(leader, 0, 8, 0, 0);
        body.addView(leader);

        // الخروج المبكر
        String[] early = {"بدون خروج مبكر", "ساعتان مبكراً", "3 ساعات مبكراً", "4 ساعات مبكراً"};
        int earlySel = s.earlyHours == 2 ? 1 : s.earlyHours == 3 ? 2 : s.earlyHours == 4 ? 3 : 0;
        final Spinner earlySpin = Ui.spinner(a, early, earlySel);
        body.addView(Ui.label(a, "الخروج المبكر (للمحافظات البعيدة)"));
        body.addView(earlySpin);

        // وقت الخروج
        final int[] departMin = {s.departMin > 0 ? s.departMin : 600};
        final TextView departBtn = Ui.button(a, "وقت الخروج الافتراضي: " + DateU.timeAr(departMin[0]), false, null);
        departBtn.setOnClickListener(v -> Ui.pickTime(a, "وقت الخروج من الوحدة", departMin[0], m -> {
            departMin[0] = m;
            departBtn.setText("وقت الخروج الافتراضي: " + DateU.timeAr(m));
        }));
        body.addView(Ui.label(a, "وقت الخروج (يُحسب تلقائياً مع الخروج المبكر)"));
        body.addView(departBtn);
        final TextView preview = Ui.tv(a, "", 12, Ui.AMBER, true);
        body.addView(preview);
        Runnable upd = () -> {
            int base = departMin[0];
            int e = earlySpin.getSelectedItemPosition() == 0 ? 0 : earlySpin.getSelectedItemPosition() + 1;
            preview.setText("وقت الخروج الفعلي: " + DateU.timeAr(Math.max(0, base - e * 60)));
        };
        earlySpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, android.view.View v, int position, long iid) { upd.run(); }
            public void onNothingSelected(AdapterView<?> p) { }
        });
        upd.run();

        // أيام المنحة
        final EditText extra = Ui.number(a, "0", String.valueOf(s.extra));
        body.addView(Ui.label(a, "أيام المنحة (تُضاف لتاريخ عودة هذا الفرد فقط)"));
        body.addView(extra);

        // تواريخ يدوية
        final long[] manualStart = {DateU.valid(s.leaveStart) ? DateU.parse(s.leaveStart) : Long.MIN_VALUE};
        final TextView startBtn = Ui.button(a, manualStart[0] == Long.MIN_VALUE ? "تاريخ بدء إجازة يدوي: غير محدد"
                : "تاريخ بدء إجازة يدوي: " + DateU.fmt(manualStart[0]), false, null);
        startBtn.setOnClickListener(v -> Ui.pickDate(a, "بداية إجازة الفرد", manualStart[0] == Long.MIN_VALUE ? DateU.today() : manualStart[0], d -> {
            manualStart[0] = d;
            startBtn.setText("تاريخ بدء إجازة يدوي: " + DateU.fmt(d));
        }));
        TextView clearStart = Ui.button(a, "مسح التاريخ اليدوي", false, v -> {
            manualStart[0] = Long.MIN_VALUE;
            startBtn.setText("تاريخ بدء إجازة يدوي: غير محدد");
        });
        body.addView(Ui.label(a, "تعديل فردي: يغيّر جدول هذا الفرد فقط ولا يمس مجموعته. اتركه فارغاً ليتبع المجموعة."));
        body.addView(startBtn);
        body.addView(clearStart);

        // العودة الفعلية
        final long[] actual = {DateU.valid(s.actualReturn) ? DateU.parse(s.actualReturn) : Long.MIN_VALUE};
        final TextView actualBtn = Ui.button(a, actual[0] == Long.MIN_VALUE ? "تاريخ العودة الفعلي: لم يسجل"
                : "تاريخ العودة الفعلي: " + DateU.fmt(actual[0]), false, null);
        actualBtn.setOnClickListener(v -> Ui.pickDate(a, "تاريخ العودة الفعلي", actual[0] == Long.MIN_VALUE ? DateU.today() : actual[0], d -> {
            actual[0] = d;
            actualBtn.setText("تاريخ العودة الفعلي: " + DateU.fmt(d));
        }));
        TextView clearActual = Ui.button(a, "مسح العودة الفعلية", false, v -> {
            actual[0] = Long.MIN_VALUE;
            actualBtn.setText("تاريخ العودة الفعلي: لم يسجل");
        });
        body.addView(Ui.label(a, "العودة الفعلية (عند رجوعه فعلاً)"));
        body.addView(actualBtn);
        body.addView(clearActual);

        // ملاحظات
        final EditText notes = Ui.input(a, "ملاحظات (منح، ظروف خاصة…)", s.notes);
        notes.setMinLines(2);
        notes.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        body.addView(Ui.label(a, "ملاحظات"));
        body.addView(notes);

        final AlertDialog[] ref = new AlertDialog[1];
        final AlertDialog dlg = Ui.formDialog(a, isNew ? "فرد جديد" : "تعديل الفرد", body, "حفظ", () -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) {
                Ui.toast(a, "اكتب اسم الفرد");
                return false;
            }
            int dp = deptSpin.getSelectedItemPosition();
            if (dp < 0 || dp >= deptIds.length) {
                Ui.toast(a, "اختر القسم");
                return false;
            }
            s.name = n;
            s.rank = rank.getText().toString().trim();
            s.deptId = deptIds[dp];
            s.grpId = selGroup[0];
            s.gov = gov.getSelectedItemPosition() == 0 ? "" : GOVS[gov.getSelectedItemPosition()];
            s.leader = leader.isChecked() ? 1 : 0;
            int ep = earlySpin.getSelectedItemPosition();
            s.earlyHours = ep == 0 ? 0 : ep + 1;
            s.departMin = departMin[0];
            s.extra = Math.max(0, ScrPermissions.parse(extra.getText().toString(), 0));
            s.notes = notes.getText().toString().trim();
            s.leaveStart = manualStart[0] == Long.MIN_VALUE ? null : DateU.iso(manualStart[0]);
            s.actualReturn = actual[0] == Long.MIN_VALUE ? null : DateU.iso(actual[0]);
            if (isNew) db.insertSoldier(s);
            else db.updateSoldier(s);
            if (after != null) after.run();
            Ui.toast(a, isNew ? "تم إضافة الفرد" : "تم حفظ التعديلات");
            return true;
        }, isNew ? null : "حذف الفرد", isNew ? null : () ->
                new AlertDialog.Builder(a).setTitle("حذف " + s.name)
                        .setMessage("سيتم حذف هذا الفرد وكل بياناته نهائياً. هل أنت متأكد؟")
                        .setPositiveButton("حذف", (x, y) -> {
                            db.deleteSoldier(s.id);
                            if (ref[0] != null) ref[0].dismiss();
                            if (after != null) after.run();
                            Ui.toast(a, "تم حذف الفرد");
                        })
                        .setNegativeButton("إلغاء", null).show());
        ref[0] = dlg;
        dlg.show();
    }
}
