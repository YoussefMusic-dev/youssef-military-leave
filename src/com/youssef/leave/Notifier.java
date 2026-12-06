package com.youssef.leave;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** تذكيرات محلية تعمل بدون إنترنت. */
class Notifier {
    static final String CH = "reminders";

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CH, "تذكيرات الإجازات", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("تنبيهات الخروج والعودة والمنح");
            nm.createNotificationChannel(ch);
        }
    }

    /** جدولة فحص يومي في الساعة المحددة. */
    static void schedule(Context c) {
        try {
            Db db = Db.get(c);
            android.app.AlarmManager am = (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(c, ReminderRx.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(c, 100, i, flags);
            int hour = Math.max(0, Math.min(23, db.getInt("notif_hour", 8)));
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, hour);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_MONTH, 1);
            am.setInexactRepeating(android.app.AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                    android.app.AlarmManager.INTERVAL_DAY, pi);
        } catch (Exception ignored) { }
    }

    private static List<Integer> days(String csv) {
        List<Integer> out = new ArrayList<>();
        if (csv == null) return out;
        for (String p : csv.split(",")) {
            try {
                int v = Integer.parseInt(p.trim());
                if (v >= 0 && v <= 30) out.add(v);
            } catch (Exception ignored) { }
        }
        return out;
    }

    /** فحص التذكيرات وإظهار الإشعارات المستحقة اليوم فقط. */
    static void check(Context c) {
        Db db = Db.get(c);
        if (db.getInt("notif_enabled", 1) == 0) return;
        long today = DateU.today();
        List<Integer> depDays = days(db.get("notif_days", "3,1,0"));
        List<Integer> retDays = days(db.get("notif_return", "1,0"));
        db.notifPurgeOld();

        for (Db.Soldier s : db.soldiers()) {
            Db.Dept d = db.dept(s.deptId);
            if (d == null) continue;
            Window w = Sched.win(db, s, today);
            if (w == null) continue;

            for (int k : depDays) {
                if (w.start != today + k) continue;
                String key = "d" + s.id + "-" + k + "-" + today;
                if (db.notifSeen(key)) continue;
                String when = k == 0 ? "اليوم" : k == 1 ? "غداً" : "بعد " + k + " أيام";
                String text = s.name + " (" + d.name + ") يخرج " + when
                        + " — الخروج " + DateU.timeAr(Sched.departMinutes(db, s))
                        + " يوم " + DateU.fmt(w.start);
                post(c, "خروج إجازة", text, (int) (s.id * 10 + 1));
                db.notifMark(key);
            }

            long ret = Sched.effRet(s, w);
            for (int k : retDays) {
                if (ret != today + k) continue;
                String key = "r" + s.id + "-" + k + "-" + today;
                if (db.notifSeen(key)) continue;
                String when = k == 0 ? "اليوم" : k == 1 ? "غداً" : "بعد " + k + " أيام";
                String text = s.name + " (" + d.name + ") يعود " + when + " — " + DateU.fmt(ret)
                        + (s.extra > 0 ? " (بعد منحة " + s.extra + " يوم)" : "");
                post(c, "عودة من الإجازة", text, (int) (s.id * 10 + 2));
                db.notifMark(key);
            }
        }
    }

    private static void post(Context c, String title, String text, int id) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || !nm.areNotificationsEnabled()) return;
            Intent i = new Intent(c, MainActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(c, id, i, flags);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(c, CH);
            else b = new Notification.Builder(c);
            b.setSmallIcon(R.drawable.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(id, b.build());
        } catch (Exception ignored) { }
    }
}
