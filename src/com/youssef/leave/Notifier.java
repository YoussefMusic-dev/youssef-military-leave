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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** تذكيرات محلية تعمل بدون إنترنت، مجمّعة حسب القسم والتاريخ. */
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

    private static List<Db.Soldier> bucket(Map<String, List<Db.Soldier>> m, String k) {
        List<Db.Soldier> l = m.get(k);
        if (l == null) {
            l = new ArrayList<>();
            m.put(k, l);
        }
        return l;
    }

    /** فحص التذكيرات وإظهار الإشعارات المستحقة اليوم فقط. */
    static void check(Context c) {
        Db db = Db.get(c);
        if (db.getInt("notif_enabled", 1) == 0) return;
        long today = DateU.today();
        List<Integer> depDays = days(db.get("notif_days", "3,1,0"));
        List<Integer> retDays = days(db.get("notif_return", "1,0"));
        db.notifPurgeOld();

        Map<String, List<Db.Soldier>> buckets = new LinkedHashMap<>();
        Map<String, String> deptName = new LinkedHashMap<>();
        Map<String, Integer> departTime = new LinkedHashMap<>();

        for (Db.Soldier s : db.soldiers()) {
            Db.Dept d = db.dept(s.deptId);
            if (d == null) continue;
            Window w = Sched.win(db, s, today);
            if (w == null) continue;

            for (int k : depDays) {
                if (w.start != today + k) continue;
                String key = "d|" + d.id + "|" + w.start + "|" + k;
                bucket(buckets, key).add(s);
                deptName.put(key, d.name);
                int t = Sched.departMinutes(db, s);
                Integer prev = departTime.get(key);
                departTime.put(key, prev == null ? t : Math.min(prev, t));
            }

            long ret = Sched.effRet(s, w);
            for (int k : retDays) {
                if (ret != today + k) continue;
                String key = "r|" + d.id + "|" + ret + "|" + k;
                bucket(buckets, key).add(s);
                deptName.put(key, d.name);
            }
        }

        for (Map.Entry<String, List<Db.Soldier>> e : buckets.entrySet()) {
            String key = e.getKey();
            if (db.notifSeen(key)) continue;
            List<Db.Soldier> list = e.getValue();
            boolean dep = key.startsWith("d");
            int k = 0;
            try {
                k = Integer.parseInt(key.substring(key.lastIndexOf('|') + 1));
            } catch (Exception ignored) { }
            String when = k == 0 ? "اليوم" : k == 1 ? "غداً" : "بعد " + k + " أيام";
            String dn = deptName.get(key);
            String title, text;
            if (dep) {
                title = "خروج إجازة";
                String time = DateU.timeAr(departTime.containsKey(key) ? departTime.get(key) : 600);
                if (list.size() == 1) {
                    text = list.get(0).name + " (" + dn + ") يخرج " + when + " — الخروج " + time;
                } else {
                    StringBuilder names = new StringBuilder();
                    for (int i = 0; i < list.size() && i < 4; i++) {
                        if (i > 0) names.append("، ");
                        names.append(list.get(i).name);
                    }
                    text = dn + ": " + list.size() + " فرداً يخرجون " + when + " — الخروج " + time
                            + " (" + names + (list.size() > 4 ? "…" : "") + ")";
                }
            } else {
                title = "عودة من الإجازة";
                if (list.size() == 1) text = list.get(0).name + " (" + dn + ") يعود " + when;
                else text = dn + ": " + list.size() + " فرداً يعودون " + when;
            }
            post(c, title, text, key.hashCode());
            db.notifMark(key);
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
