#!/usr/bin/env python3
"""Drive the whole app on an emulator with adb + uiautomator. Any crash, ANR, lost process,
lost foreground, missing expected screen text or the app's own error screen fails the run."""
import re, subprocess, sys, time, os
import xml.etree.ElementTree as ET

PKG = "com.youssef.leave"
ACT = PKG + "/.MainActivity"
OUT = "smoke-out"
os.makedirs(OUT, exist_ok=True)
visited = []
shots = 0

def adb(*a, check=False, raw=False):
    r = subprocess.run(["adb"] + list(a), capture_output=True, timeout=120)
    return r.stdout if raw else r.stdout.decode("utf-8", "replace")

def shot(tag):
    global shots
    shots += 1
    data = adb("exec-out", "screencap", "-p", raw=True)
    open(f"{OUT}/{shots:02d}-{tag}.png", "wb").write(data)

def fail(msg):
    print("DRIVE FAIL:", msg)
    open(f"{OUT}/logcat.txt", "w").write(adb("logcat", "-d"))
    shot("FAIL")
    open(f"{OUT}/result.txt", "w").write("RESULT=FAIL: " + msg + "\nVisited so far:\n" + "\n".join(visited) + "\n")
    sys.exit(1)

def dump():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
        x = adb("shell", "cat", "/sdcard/u.xml")
        i = x.find("<?xml")
        if i >= 0:
            try:
                root = ET.fromstring(x[i:])
                nodes = []
                for n in root.iter("node"):
                    if n.get("package") != PKG:
                        continue
                    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
                    if not m:
                        continue
                    l, t, r, b = map(int, m.groups())
                    nodes.append({"text": n.get("text", ""), "cls": n.get("class", ""), "x": (l + r) // 2, "y": (t + b) // 2, "top": t})
                if nodes:
                    return nodes
            except ET.ParseError:
                pass
        time.sleep(1.5)
    fail("uiautomator could not read the screen")

def crash_check(step):
    pid = adb("shell", "pidof", PKG).strip()
    if not pid:
        fail(f"[{step}] process is not alive")
    log = adb("logcat", "-d")
    lines = log.splitlines()
    for i, l in enumerate(lines):
        if "FATAL EXCEPTION" in l and any(PKG in z for z in lines[i:i + 8]):
            fail(f"[{step}] FATAL EXCEPTION for {PKG}:\n" + "\n".join(lines[i:i + 25]))
        if "AndroidRuntime" in l and PKG in l and " E " in l:
            fail(f"[{step}] AndroidRuntime error for {PKG}: {l}")
        if "ANR in " + PKG in l:
            fail(f"[{step}] ANR in {PKG}")
    fg = adb("shell", "dumpsys", "activity", "activities")
    res = [z for z in fg.splitlines() if "topResumedActivity" in z or "mResumedActivity" in z]
    if not any(ACT in z for z in res):
        fail(f"[{step}] MainActivity is not the resumed activity: {res[:2]}")
    return pid

def texts(nodes):
    return [n["text"] for n in nodes if n["text"]]

def wait_for(text, exact=True, timeout=12):
    end = time.time() + timeout
    while time.time() < end:
        nodes = dump()
        hits = [n for n in nodes if n["text"] and ((n["text"] == text) if exact else (text in n["text"]))]
        if hits:
            return nodes, hits
        time.sleep(1)
    return dump(), []

def tap_xy(n):
    adb("shell", "input", "tap", str(n["x"]), str(n["y"]))
    time.sleep(1.5)

def tap(text, exact=True, which="first", step=None, timeout=12):
    nodes, hits = wait_for(text, exact, timeout)
    if not hits:
        fail(f"[{step or text}] could not find '{text}' on screen. Screen had: {texts(nodes)[:25]}")
    hits.sort(key=lambda n: n["y"])
    tap_xy(hits[-1] if which == "last" else hits[0])

def expect(text, step, exact=False, timeout=12):
    nodes, hits = wait_for(text, exact, timeout)
    if not hits:
        fail(f"[{step}] expected '{text}' on screen. Screen had: {texts(nodes)[:25]}")
    return nodes

def check(step, expect_text=None, exact=False):
    nodes = expect(expect_text, step, exact) if expect_text else dump()
    if any("تعذر عرض الشاشة" in t for t in texts(nodes)):
        fail(f"[{step}] the app showed its own screen error: {[t for t in texts(nodes) if 'تعذر' in t]}")
    pid = crash_check(step)
    top = [t for t in texts(nodes) if t][:4]
    visited.append(f"{step}  | on screen: {' / '.join(top)}  | pid {pid}")
    print("OK ", visited[-1])
    shot(re.sub(r"[^A-Za-z0-9]+", "_", step)[:30] or "step")

def tab(name):
    tap(name, which="last", step="tab " + name)

def dismiss():
    nodes = dump()
    if any(n["text"] == "إلغاء" for n in nodes):
        tap("إلغاء", step="dismiss")

def more(item):
    tab("المزيد")
    tap(item, which="last", step="more " + item)


import re as _re
_m = _re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size"))
_w, _h = (int(_m.group(1)), int(_m.group(2))) if _m else (1080, 2400)

def scroll_to(text, tries=8):
    for _i in range(tries):
        if any(n["text"] == text for n in dump()):
            return
        adb("shell", "input", "swipe", str(_w // 2), str(int(_h * 0.75)), str(_w // 2), str(int(_h * 0.30)), "400"); time.sleep(1)

def pdf_export(label, step):
    scroll_to(label)
    tap(label, step=step)
    hits, seen = [], []
    end = time.time() + 25
    while time.time() < end and not hits:
        adb("shell", "uiautomator", "dump", "/sdcard/u2.xml")
        x = adb("shell", "cat", "/sdcard/u2.xml")
        i = x.find("<?xml")
        if i >= 0:
            try:
                for n in ET.fromstring(x[i:]).iter("node"):
                    t = n.get("text", "")
                    if t:
                        seen.append(t)
                    mm = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
                    if mm and t.strip().lower() == "save" and n.get("package") != PKG:
                        l, tt, r, b = map(int, mm.groups())
                        hits.append({"x": (l + r) // 2, "y": (tt + b) // 2})
            except ET.ParseError:
                pass
        if not hits:
            time.sleep(1.5)
    if not hits:
        fail(f"[{step}] the system save dialog did not appear. Screen had: {seen[:25]}")
    shot("savedialog")
    tap_xy(hits[-1])
    time.sleep(4)
    crash_check(step)
    nodes, hits = wait_for("تصدير PDF", True, 15)
    if not hits:
        scroll_to("تصدير PDF")
    check(step + " (back on reports, process alive)")

adb("logcat", "-c")
check("launch", "الرئيسية")

# 1. الرئيسية
tab("الرئيسية"); check("1 الرئيسية (dashboard)")

# 2. الأذونات: open a permission group, add a soldier (writes to the database)
tab("الأذونات"); check("2 الأذونات", "دورة الأذونات")
tap("قائمة الأفراد", step="open permission group"); check("2b permission group detail (DB read)", "إضافة فرد")
tap("+ إضافة فرد", step="open new soldier form"); check("2c new soldier form", "فرد جديد")
nodes = dump()
edits = sorted([n for n in nodes if n["cls"] == "android.widget.EditText"], key=lambda n: n["y"])
if not edits:
    fail("[2c] soldier form has no text field")
tap_xy(edits[0]); adb("shell", "input", "text", "TestSoldier"); time.sleep(1); adb("shell", "input", "keyevent", "4"); time.sleep(1)
tap("حفظ", which="last", step="save soldier"); check("2d soldier saved (DB write)", "TestSoldier")
tap("TestSoldier", exact=False, step="open soldier record"); check("2e soldier record opened", "تعديل الفرد")
dismiss(); check("2f soldier record closed")

# 3. الخوارج: open an external department
tab("الخوارج"); check("3 الخوارج")
tap("الأفراد والمجموعات", step="open external department"); check("3b external department detail (DB read)", "إضافة فرد")

# 4. التقويم
tab("التقويم"); check("4 التقويم", "عرض")
for b in ["عرض سنوي", "عرض الشهر", "›", "‹", "الشهر الحالي"]:
    tap(b, step="calendar " + b); check("4 calendar: " + b)

# 5. المزيد: the four remaining sections
more("تصاريح الإجازات"); check("5 تصاريح الإجازات", "الفترة")
for b in ["هذا الأسبوع", "اليوم"]:
    tap(b, step="permits " + b); check("5 permits: " + b)
more("إدارة الأفراد"); check("6 إدارة الأفراد", "الأفراد")
cur = "الأقدمية"
for opt in ["الاسم", "القسم", "الحالة", "الأقدمية"]:
    nodes, lab = wait_for("الترتيب")
    if not lab:
        fail("[sort label] could not find 'الترتيب' on screen")
    below = sorted([n for n in nodes if n["text"] and n["y"] > lab[0]["y"]], key=lambda n: n["y"])
    tap_xy(below[0])
    tap(opt, which="last", step="sort by " + opt); check("6a personnel sorted by " + opt, "TestSoldier")
    cur = opt
tap("TestSoldier", exact=False, step="personnel soldier"); check("6b soldier record from personnel list", "تعديل الفرد")
dismiss(); check("6c closed")
more("التقارير"); check("7 التقارير", "تقارير")
pdf_export("قائمة الأفراد", "7a PDF export: personnel list")
pdf_export("كشوف التصاريح (اليوم)", "7b PDF export: permits today")
pdf_export("تقرير اليوم الكامل", "7c PDF export: full daily report")
listing = adb("shell", "ls", "-l", "/sdcard/Download")
open(f"{OUT}/download-listing.txt", "w").write(listing)
pdfs = re.findall(r"(Leave-permits-for-soldiers_\S+\.pdf)", listing)
if len(pdfs) < 3:
    fail("[pdf files] expected 3 exported PDFs in /sdcard/Download, found: " + repr(pdfs) + " listing: " + listing)
os.makedirs(f"{OUT}/pdf", exist_ok=True)
for p in pdfs:
    adb("pull", "/sdcard/Download/" + p, f"{OUT}/pdf/{p}")
    head = open(f"{OUT}/pdf/{p}", "rb").read(5)
    if head != b"%PDF-" or os.path.getsize(f"{OUT}/pdf/{p}") < 1000:
        fail("[pdf files] " + p + " is not a valid PDF")
    visited.append(f"7d PDF file produced and pulled: {p} ({os.path.getsize(f'{OUT}/pdf/{p}')} bytes)")
more("النسخ الاحتياطي والإعدادات"); check("8 النسخ الاحتياطي والإعدادات", "النسخ الاحتياطي")
scroll_to("تغيير وقت الخروج الافتراضي")
tap("تغيير وقت الخروج الافتراضي", step="settings time picker"); check("8b default depart-time picker opened")
dismiss(); check("8c picker closed")

# 6. Revisit the data screens now that a soldier exists
tab("الرئيسية"); check("9 الرئيسية with data")
tab("التقويم"); check("9b التقويم with data")
tab("الأذونات"); check("9c الأذونات with data", "دورة الأذونات")

# 10. Bulk data: enough soldiers to push the personnel PDF onto a second page
tab("الأذونات"); tap("قائمة الأفراد", step="bulk: open permission group"); check("10 bulk: permission group", "إضافة فرد")
for i in range(1, 46):
    nm = "Soldier%02d" % i
    tap("+ إضافة فرد", step="bulk: open form " + nm); expect("فرد جديد", "bulk form " + nm)
    ed = sorted([n for n in dump() if n["cls"] == "android.widget.EditText"], key=lambda n: n["y"])
    tap_xy(ed[0]); adb("shell", "input", "text", nm); time.sleep(0.5); adb("shell", "input", "keyevent", "4"); time.sleep(0.5)
    tap("حفظ", which="last", step="bulk: save " + nm)
    expect("+ إضافة فرد", "bulk saved " + nm)
    crash_check("bulk " + nm)
check("10b bulk: 45 extra soldiers added (total 46)", "46", exact=True)
before = set(l.strip() for l in adb("shell", "ls", "-1", "/sdcard/Download").splitlines() if l.strip().endswith(".pdf"))
more("التقارير"); check("10c reports with 46 soldiers", "تقارير")
pdf_export("قائمة الأفراد", "10d PDF export: personnel list with 46 soldiers")
after = set(l.strip() for l in adb("shell", "ls", "-1", "/sdcard/Download").splitlines() if l.strip().endswith(".pdf"))
new_files = sorted(after - before)
if not new_files:
    fail("[10e] the long personnel PDF was not produced")
os.makedirs(f"{OUT}/pdf-long", exist_ok=True)
for p in new_files:
    adb("pull", "/sdcard/Download/" + p, f"{OUT}/pdf-long/{p}")
    visited.append(f"10e long PDF produced and pulled: {p} ({os.path.getsize(f'{OUT}/pdf-long/{p}')} bytes)")

report = "RESULT=PASS: drove the app through %d checked steps, no crash, no ANR, no error screen, MainActivity resumed after every step\n" % len(visited)
report += "\n".join(visited) + "\n"
open(f"{OUT}/result.txt", "w").write(report)
open(f"{OUT}/logcat.txt", "w").write(adb("logcat", "-d"))
print(report)
