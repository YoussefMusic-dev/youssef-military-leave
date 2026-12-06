package com.youssef.leave;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** قاعدة البيانات المحلية: كل شيء يعمل بدون إنترنت. */
public class Db extends SQLiteOpenHelper {
    private static final String NAME = "leave.db";
    private static final int VERSION = 1;
    private static Db inst;

    public static synchronized Db get(Context c) {
        if (inst == null) inst = new Db(c.getApplicationContext());
        return inst;
    }

    private Db(Context c) { super(c, NAME, null, VERSION); }

    public static class Dept {
        public long id;
        public String name = "";
        public String kind = "external"; // permission | external
        public int leaveDays = 15, dutyDays = 15, insideTarget = 0, leaveTarget = 0, sort = 0, builtin = 0;
        public String anchor;
    }

    public static class Grp {
        public long id, deptId;
        public String name = "";
        public String anchor;
        public int sort = 0;
    }

    public static class Soldier {
        public long id, deptId;
        public long grpId = 0;
        public String name = "", rank = "", gov = "", leaveStart, actualReturn, notes = "";
        public int extra = 0, earlyHours = 0, departMin = 600, seniority = 0, leader = 0;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE dept(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, kind TEXT NOT NULL DEFAULT 'external'," +
                " leave_days INTEGER NOT NULL DEFAULT 15, duty_days INTEGER NOT NULL DEFAULT 15, inside_target INTEGER NOT NULL DEFAULT 0," +
                " leave_target INTEGER NOT NULL DEFAULT 0, anchor TEXT, sort INTEGER NOT NULL DEFAULT 0, builtin INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE grp(id INTEGER PRIMARY KEY AUTOINCREMENT, dept_id INTEGER NOT NULL, name TEXT NOT NULL," +
                " anchor TEXT, sort INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE soldier(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, rank TEXT, dept_id INTEGER," +
                " grp_id INTEGER NOT NULL DEFAULT 0, gov TEXT, leave_start TEXT, actual_return TEXT, notes TEXT," +
                " extra INTEGER NOT NULL DEFAULT 0, early_hours INTEGER NOT NULL DEFAULT 0, depart_min INTEGER NOT NULL DEFAULT 600," +
                " seniority INTEGER NOT NULL DEFAULT 0, leader INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE setting(k TEXT PRIMARY KEY, v TEXT)");
        db.execSQL("CREATE TABLE notif_log(k TEXT PRIMARY KEY, d TEXT)");
        seed(db);
    }

    private void seed(SQLiteDatabase db) {
        String today = DateU.iso(DateU.today());
        String[] perms = {"الإذن الأول", "الإذن الثاني", "الإذن الثالث"};
        for (int i = 0; i < perms.length; i++) {
            ContentValues v = new ContentValues();
            v.put("name", perms[i]);
            v.put("kind", "permission");
            v.put("leave_days", 10);
            v.put("duty_days", 20);
            v.put("anchor", today);
            v.put("sort", i);
            v.put("builtin", 1);
            db.insert("dept", null, v);
        }
        String[] ext = {"الشؤون", "المطبخ", "الكانتين", "الحماية المدنية", "الكاميرات", "شواويش الكتيبة", "شواويش الأمن"};
        for (int i = 0; i < ext.length; i++) {
            ContentValues v = new ContentValues();
            v.put("name", ext[i]);
            v.put("kind", "external");
            v.put("leave_days", 15);
            v.put("duty_days", 15);
            v.put("anchor", today);
            v.put("sort", i);
            long id = db.insert("dept", null, v);
            db.execSQL("INSERT INTO grp(dept_id,name,sort) VALUES(" + id + ",'أ',1)");
            db.execSQL("INSERT INTO grp(dept_id,name,sort) VALUES(" + id + ",'ب',2)");
        }
        put(db, "perm_leave", "10");
        put(db, "perm_duty", "20");
        put(db, "perm_anchor", today);
        put(db, "notif_enabled", "1");
        put(db, "notif_days", "3,1,0");
        put(db, "notif_return", "1,0");
        put(db, "notif_hour", "8");
        put(db, "def_depart", "600");
    }

    private static void put(SQLiteDatabase db, String k, String v) {
        ContentValues cv = new ContentValues();
        cv.put("k", k);
        cv.put("v", v);
        db.insertWithOnConflict("setting", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int o, int n) { }

    // ---------------- الإعدادات ----------------
    public String get(String k, String def) {
        Cursor c = getReadableDatabase().rawQuery("SELECT v FROM setting WHERE k=?", new String[]{k});
        String r = def;
        if (c.moveToFirst()) r = c.getString(0);
        c.close();
        return r;
    }

    public int getInt(String k, int def) {
        try { return Integer.parseInt(get(k, String.valueOf(def)).trim()); } catch (Exception e) { return def; }
    }

    public void set(String k, String v) {
        ContentValues cv = new ContentValues();
        cv.put("k", k);
        cv.put("v", v);
        getWritableDatabase().insertWithOnConflict("setting", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public boolean notifSeen(String key) {
        Cursor c = getReadableDatabase().rawQuery("SELECT 1 FROM notif_log WHERE k=?", new String[]{key});
        boolean r = c.moveToFirst();
        c.close();
        return r;
    }

    public void notifMark(String key) {
        ContentValues cv = new ContentValues();
        cv.put("k", key);
        cv.put("d", DateU.iso(DateU.today()));
        getWritableDatabase().insertWithOnConflict("notif_log", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void notifPurgeOld() {
        long cut = DateU.today() - 30;
        getWritableDatabase().delete("notif_log", "d < ?", new String[]{DateU.iso(cut)});
    }

    // ---------------- الأقسام ----------------
    public List<Dept> depts(String kind) {
        List<Dept> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,name,kind,leave_days,duty_days,inside_target,leave_target,anchor,sort,builtin FROM dept" +
                        (kind == null ? "" : " WHERE kind=?") + " ORDER BY sort,id",
                kind == null ? null : new String[]{kind});
        while (c.moveToNext()) out.add(mapDept(c));
        c.close();
        return out;
    }

    public Dept dept(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,name,kind,leave_days,duty_days,inside_target,leave_target,anchor,sort,builtin FROM dept WHERE id=?",
                new String[]{String.valueOf(id)});
        Dept d = c.moveToFirst() ? mapDept(c) : null;
        c.close();
        return d;
    }

    private Dept mapDept(Cursor c) {
        Dept d = new Dept();
        d.id = c.getLong(0);
        d.name = c.getString(1);
        d.kind = c.getString(2);
        d.leaveDays = c.getInt(3);
        d.dutyDays = c.getInt(4);
        d.insideTarget = c.getInt(5);
        d.leaveTarget = c.getInt(6);
        d.anchor = c.isNull(7) ? null : c.getString(7);
        d.sort = c.getInt(8);
        d.builtin = c.getInt(9);
        return d;
    }

    public long insertDept(Dept d) {
        ContentValues v = new ContentValues();
        v.put("name", d.name);
        v.put("kind", d.kind);
        v.put("leave_days", d.leaveDays);
        v.put("duty_days", d.dutyDays);
        v.put("inside_target", d.insideTarget);
        v.put("leave_target", d.leaveTarget);
        v.put("anchor", d.anchor == null ? DateU.iso(DateU.today()) : d.anchor);
        v.put("sort", nextSort("dept", "kind", d.kind));
        v.put("builtin", 0);
        long id = getWritableDatabase().insert("dept", null, v);
        if ("external".equals(d.kind)) {
            insertGroup(id, "أ", null);
            insertGroup(id, "ب", null);
        }
        return id;
    }

    public void updateDept(Dept d) {
        ContentValues v = new ContentValues();
        v.put("name", d.name);
        v.put("leave_days", d.leaveDays);
        v.put("duty_days", d.dutyDays);
        v.put("inside_target", d.insideTarget);
        v.put("leave_target", d.leaveTarget);
        v.put("anchor", d.anchor);
        getWritableDatabase().update("dept", v, "id=?", new String[]{String.valueOf(d.id)});
    }

    public void deleteDept(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("grp", "dept_id=?", new String[]{String.valueOf(id)});
        db.delete("dept", "id=?", new String[]{String.valueOf(id)});
    }

    public int soldierCountInDept(long deptId) {
        return count("SELECT COUNT(*) FROM soldier WHERE dept_id=" + deptId);
    }

    // ---------------- المجموعات ----------------
    public List<Grp> groups(long deptId) {
        List<Grp> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id,dept_id,name,anchor,sort FROM grp WHERE dept_id=? ORDER BY sort,id",
                new String[]{String.valueOf(deptId)});
        while (c.moveToNext()) {
            Grp g = new Grp();
            g.id = c.getLong(0);
            g.deptId = c.getLong(1);
            g.name = c.getString(2);
            g.anchor = c.isNull(3) ? null : c.getString(3);
            g.sort = c.getInt(4);
            out.add(g);
        }
        c.close();
        return out;
    }

    public Grp group(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT id,dept_id,name,anchor,sort FROM grp WHERE id=?",
                new String[]{String.valueOf(id)});
        Grp g = null;
        if (c.moveToFirst()) {
            g = new Grp();
            g.id = c.getLong(0);
            g.deptId = c.getLong(1);
            g.name = c.getString(2);
            g.anchor = c.isNull(3) ? null : c.getString(3);
            g.sort = c.getInt(4);
        }
        c.close();
        return g;
    }

    public long insertGroup(long deptId, String name, String anchor) {
        ContentValues v = new ContentValues();
        v.put("dept_id", deptId);
        v.put("name", name);
        v.put("anchor", anchor);
        v.put("sort", nextSort("grp", "dept_id", String.valueOf(deptId)));
        return getWritableDatabase().insert("grp", null, v);
    }

    public void updateGroup(Grp g) {
        ContentValues v = new ContentValues();
        v.put("name", g.name);
        v.put("anchor", g.anchor);
        v.put("sort", g.sort);
        getWritableDatabase().update("grp", v, "id=?", new String[]{String.valueOf(g.id)});
    }

    public void deleteGroup(long id) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("grp_id", 0);
        db.update("soldier", v, "grp_id=?", new String[]{String.valueOf(id)});
        db.delete("grp", "id=?", new String[]{String.valueOf(id)});
    }

    public int countInGroup(long grpId) {
        return count("SELECT COUNT(*) FROM soldier WHERE grp_id=" + grpId);
    }

    private int nextSort(String table, String col, String val) {
        Cursor c = getReadableDatabase().rawQuery("SELECT COALESCE(MAX(sort),0)+1 FROM " + table + " WHERE " + col + "=?",
                new String[]{val});
        int r = 1;
        if (c.moveToFirst()) r = c.getInt(0);
        c.close();
        return r;
    }

    // ---------------- الأفراد ----------------
    private static final String SOL_COLS = "id,name,rank,dept_id,grp_id,gov,leave_start,actual_return,notes,extra,early_hours,depart_min,seniority,leader";

    public List<Soldier> soldiers() {
        List<Soldier> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + SOL_COLS + " FROM soldier ORDER BY dept_id, leader DESC, seniority, id", null);
        while (c.moveToNext()) out.add(mapSoldier(c));
        c.close();
        return out;
    }

    public List<Soldier> soldiersOf(long deptId) {
        List<Soldier> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + SOL_COLS + " FROM soldier WHERE dept_id=? ORDER BY leader DESC, seniority, id",
                new String[]{String.valueOf(deptId)});
        while (c.moveToNext()) out.add(mapSoldier(c));
        c.close();
        return out;
    }

    public Soldier soldier(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + SOL_COLS + " FROM soldier WHERE id=?",
                new String[]{String.valueOf(id)});
        Soldier s = c.moveToFirst() ? mapSoldier(c) : null;
        c.close();
        return s;
    }

    private Soldier mapSoldier(Cursor c) {
        Soldier s = new Soldier();
        s.id = c.getLong(0);
        s.name = c.getString(1) == null ? "" : c.getString(1);
        s.rank = c.getString(2) == null ? "" : c.getString(2);
        s.deptId = c.getLong(3);
        s.grpId = c.getLong(4);
        s.gov = c.getString(5) == null ? "" : c.getString(5);
        s.leaveStart = c.isNull(6) ? null : c.getString(6);
        s.actualReturn = c.isNull(7) ? null : c.getString(7);
        s.notes = c.getString(8) == null ? "" : c.getString(8);
        s.extra = c.getInt(9);
        s.earlyHours = c.getInt(10);
        s.departMin = c.getInt(11);
        s.seniority = c.getInt(12);
        s.leader = c.getInt(13);
        return s;
    }

    public long insertSoldier(Soldier s) {
        ContentValues v = soldierValues(s);
        if (s.seniority == 0) v.put("seniority", nextSeniority(s.deptId));
        return getWritableDatabase().insert("soldier", null, v);
    }

    public void updateSoldier(Soldier s) {
        getWritableDatabase().update("soldier", soldierValues(s), "id=?", new String[]{String.valueOf(s.id)});
    }

    private ContentValues soldierValues(Soldier s) {
        ContentValues v = new ContentValues();
        v.put("name", s.name);
        v.put("rank", s.rank);
        v.put("dept_id", s.deptId);
        v.put("grp_id", s.grpId);
        v.put("gov", s.gov);
        v.put("leave_start", s.leaveStart);
        v.put("actual_return", s.actualReturn);
        v.put("notes", s.notes);
        v.put("extra", s.extra);
        v.put("early_hours", s.earlyHours);
        v.put("depart_min", s.departMin);
        v.put("seniority", s.seniority);
        v.put("leader", s.leader);
        return v;
    }

    public void deleteSoldier(long id) {
        getWritableDatabase().delete("soldier", "id=?", new String[]{String.valueOf(id)});
    }

    private int nextSeniority(long deptId) {
        Cursor c = getReadableDatabase().rawQuery("SELECT COALESCE(MAX(seniority),0)+1 FROM soldier WHERE dept_id=?",
                new String[]{String.valueOf(deptId)});
        int r = 1;
        if (c.moveToFirst()) r = c.getInt(0);
        c.close();
        return r;
    }

    public void moveSeniority(Soldier s, int delta) {
        List<Soldier> list = soldiersOf(s.deptId);
        int idx = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id == s.id) idx = i;
        int t = idx + delta;
        if (idx < 0 || t < 0 || t >= list.size()) return;
        Soldier a = list.get(idx), b = list.get(t);
        SQLiteDatabase db = getWritableDatabase();
        ContentValues va = new ContentValues();
        va.put("seniority", b.seniority == a.seniority ? (t + 1) : b.seniority);
        ContentValues vb = new ContentValues();
        vb.put("seniority", a.seniority == b.seniority ? (idx + 1) : a.seniority);
        db.update("soldier", va, "id=?", new String[]{String.valueOf(a.id)});
        db.update("soldier", vb, "id=?", new String[]{String.valueOf(b.id)});
        // ضمان ترتيب ثابت
        List<Soldier> after = soldiersOf(s.deptId);
        for (int i = 0; i < after.size(); i++) {
            ContentValues cv = new ContentValues();
            cv.put("seniority", i + 1);
            db.update("soldier", cv, "id=?", new String[]{String.valueOf(after.get(i).id)});
        }
    }

    public int count(String sql) {
        Cursor c = getReadableDatabase().rawQuery(sql, null);
        int r = 0;
        if (c.moveToFirst()) r = c.getInt(0);
        c.close();
        return r;
    }

    /** إغلاق القاعدة قبل النسخ الاحتياطي أو الاستعادة. */
    public void checkpoint() {
        try {
            getWritableDatabase().execSQL("PRAGMA wal_checkpoint(FULL)");
        } catch (Exception ignored) { }
    }

    public static synchronized void reset() {
        if (inst != null) {
            try { inst.close(); } catch (Exception ignored) { }
            inst = null;
        }
    }
}
