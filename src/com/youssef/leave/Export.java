package com.youssef.leave;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.PageRange;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintDocumentInfo;
import android.print.PrintManager;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** حفظ الملفات على الجهاز واستعادتها وطباعتها، كل ذلك بدون إنترنت. */
class Export {
    private static byte[] pendingData;
    private static String pendingName;
    static final int REQ_SAVE = 1001, REQ_OPEN = 1002;

    static void save(Activity a, String mime, String filename, byte[] data) {
        pendingData = data;
        pendingName = filename;
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType(mime);
            i.putExtra(Intent.EXTRA_TITLE, filename);
            a.startActivityForResult(i, REQ_SAVE);
        } catch (Exception e) {
            Ui.toast(a, "لا يوجد تطبيق لحفظ الملفات على الجهاز");
        }
    }

    static void pickBackup(Activity a) {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            a.startActivityForResult(i, REQ_OPEN);
        } catch (Exception e) {
            Ui.toast(a, "لا يوجد تطبيق لاختيار الملفات");
        }
    }

    static void onResult(MainActivity a, int req, int res, Intent data) {
        if (res != Activity.RESULT_OK || data == null || data.getData() == null) {
            pendingData = null;
            return;
        }
        Uri uri = data.getData();
        if (req == REQ_SAVE) {
            if (pendingData == null) return;
            try {
                OutputStream os = a.getContentResolver().openOutputStream(uri, "wt");
                if (os == null) throw new Exception("stream");
                os.write(pendingData);
                os.flush();
                os.close();
                Ui.toast(a, "تم حفظ الملف: " + (pendingName == null ? "" : pendingName));
            } catch (Exception e) {
                Ui.toast(a, "تعذر حفظ الملف: " + e.getMessage());
            }
            pendingData = null;
        } else if (req == REQ_OPEN) {
            restore(a, uri);
        }
    }

    static void print(Activity a, String jobName, final byte[] pdf) {
        try {
            PrintManager pm = (PrintManager) a.getSystemService(Context.PRINT_SERVICE);
            if (pm == null) {
                Ui.toast(a, "خدمة الطباعة غير متاحة على هذا الجهاز");
                return;
            }
            pm.print(jobName, new PrintDocumentAdapter() {
                @Override
                public void onLayout(PrintAttributes oldA, PrintAttributes newA, CancellationSignal sig,
                                     LayoutResultCallback cb, Bundle extras) {
                    if (sig.isCanceled()) {
                        cb.onLayoutCancelled();
                        return;
                    }
                    PrintDocumentInfo info = new PrintDocumentInfo.Builder("report.pdf")
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                            .build();
                    cb.onLayoutFinished(info, true);
                }

                @Override
                public void onWrite(PageRange[] pages, ParcelFileDescriptor dest, CancellationSignal sig,
                                    WriteResultCallback cb) {
                    try {
                        FileOutputStream os = new FileOutputStream(dest.getFileDescriptor());
                        os.write(pdf);
                        os.flush();
                        os.close();
                        cb.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
                    } catch (Exception e) {
                        cb.onWriteFailed(e.getMessage());
                    }
                }
            }, null);
        } catch (Exception e) {
            Ui.toast(a, "تعذر بدء الطباعة: " + e.getMessage());
        }
    }

    /** نسخة احتياطية كاملة من قاعدة البيانات. */
    static void backup(final MainActivity a) {
        try {
            Db db = Db.get(a);
            db.checkpoint();
            File f = a.getDatabasePath("leave.db");
            if (!f.exists()) {
                Ui.toast(a, "لا توجد بيانات بعد");
                return;
            }
            byte[] data = readFile(f);
            String name = "Leave-permits-for-soldiers_backup_" + DateU.iso(DateU.today()) + ".db";
            save(a, "application/octet-stream", name, data);
        } catch (Exception e) {
            Ui.toast(a, "تعذر إنشاء النسخة: " + e.getMessage());
        }
    }

    private static void restore(final MainActivity a, final Uri uri) {
        new AlertDialog.Builder(a)
                .setTitle("استعادة نسخة احتياطية")
                .setMessage("سيتم استبدال كل البيانات الحالية ببيانات الملف المختار. لا يمكن الرجوع بعد الاستعادة. هل تريد المتابعة؟")
                .setPositiveButton("استعادة", (x, y) -> doRestore(a, uri))
                .setNeutralButton("نسخة احتياطية أولاً", (x, y) -> backup(a))
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private static void doRestore(MainActivity a, Uri uri) {
        try {
            InputStream in = a.getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception("لا يمكن قراءة الملف");
            File tmp = new File(a.getCacheDir(), "restore.tmp");
            FileOutputStream out = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();

            byte[] head = new byte[16];
            FileInputStream check = new FileInputStream(tmp);
            int r = check.read(head);
            check.close();
            String magic = new String(head, 0, Math.max(0, r), "US-ASCII");
            if (!magic.startsWith("SQLite format 3")) {
                Ui.toast(a, "الملف ليس نسخة احتياطية صالحة");
                return;
            }

            Db.reset();
            File dbFile = a.getDatabasePath("leave.db");
            File dir = dbFile.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            File wal = new File(dbFile.getPath() + "-wal");
            File shm = new File(dbFile.getPath() + "-shm");
            if (wal.exists()) wal.delete();
            if (shm.exists()) shm.delete();
            FileOutputStream os = new FileOutputStream(dbFile);
            FileInputStream is = new FileInputStream(tmp);
            while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
            os.close();
            is.close();
            tmp.delete();
            Db.reset();
            Db.get(a);
            Notifier.schedule(a);
            a.reload();
            Ui.toast(a, "تمت استعادة النسخة الاحتياطية");
        } catch (Exception e) {
            Ui.toast(a, "تعذرت الاستعادة: " + e.getMessage());
        }
    }

    static byte[] readFile(File f) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        FileInputStream in = new FileInputStream(f);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toByteArray();
    }
}
