package com.youssef.leave;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/** توليد تقارير PDF عربية باتجاه من اليمين لليسار، مع شعار التطبيق في رأس كل صفحة. */
class PdfR {
    private static final int PORTRAIT_W = 595, PORTRAIT_H = 842;
    private static final int LAND_W = 842, LAND_H = 595;
    private static final float MARGIN = 22;
    private static final float BAND = 78;
    private static final float LOGO = 40;

    private static final String APP = "Leave permits for soldiers";

    static byte[] build(Context ctx, String title, String sub, String[] headers, List<String[]> rows,
                        float[] widths, boolean landscape) throws IOException {
        int W = landscape ? LAND_W : PORTRAIT_W;
        int H = landscape ? LAND_H : PORTRAIT_H;
        float avail = W - 2 * MARGIN;

        float total = 0;
        for (float w : widths) total += w;
        float[] colW = new float[widths.length];
        for (int i = 0; i < widths.length; i++) colW[i] = avail * widths[i] / total;
        float[] rightEdge = new float[widths.length];
        float x = W - MARGIN;
        for (int i = 0; i < widths.length; i++) {
            rightEdge[i] = x;
            x -= colW[i];
        }

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint line = new Paint();
        line.setColor(0xFFD8D7CE);
        line.setStrokeWidth(0.7f);
        Paint zebra = new Paint();
        zebra.setColor(0xFFF7F6F1);

        Typeface reg = Typeface.create("sans-serif", Typeface.NORMAL);
        Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);
        Bitmap logo = loadLogo(ctx);

        PdfDocument doc = new PdfDocument();
        int pageNo = 1;
        int idx = 0;
        String generated = "تاريخ التقرير: " + DateU.fmtFull(DateU.today()) + " — " + DateU.timeAr(nowMinutes());

        try {
            while (true) {
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(W, H, pageNo).create();
                PdfDocument.Page page = doc.startPage(info);
                Canvas c = page.getCanvas();
                drawBand(c, W, logo, title, sub, generated, p, reg, bold);

                float y = BAND + 12;
                Paint head = new Paint();
                head.setColor(0xFF24483A);
                c.drawRect(MARGIN, y, W - MARGIN, y + 22, head);
                p.setTypeface(bold);
                p.setColor(Color.WHITE);
                p.setTextAlign(Paint.Align.RIGHT);
                for (int i = 0; i < headers.length; i++) {
                    p.setTextSize(sizeToFit(p, headers[i], colW[i] - 8, 8.8f, 6.4f));
                    c.drawText(fit(headers[i], p, colW[i] - 8), rightEdge[i] - 4, y + 15, p);
                }
                y += 22;

                p.setTypeface(reg);
                p.setTextSize(8.6f);
                float rowH = 19;

                while (idx < rows.size()) {
                    if (y + rowH > H - MARGIN - 26) break;
                    String[] row = rows.get(idx);
                    if (idx % 2 == 1) c.drawRect(MARGIN, y, W - MARGIN, y + rowH, zebra);
                    p.setColor(0xFF1F2320);
                    p.setTextAlign(Paint.Align.RIGHT);
                    for (int i = 0; i < headers.length && i < row.length; i++) {
                        String t = row[i] == null ? "" : row[i];
                        p.setTextSize(sizeToFit(p, t, colW[i] - 8, 8.6f, 6.8f));
                        c.drawText(fit(t, p, colW[i] - 8), rightEdge[i] - 4, y + 13, p);
                    }
                    c.drawLine(MARGIN, y + rowH, W - MARGIN, y + rowH, line);
                    y += rowH;
                    idx++;
                }

                for (int i = 0; i < headers.length; i++) {
                    c.drawLine(rightEdge[i] - colW[i], BAND + 12, rightEdge[i] - colW[i], y, line);
                }
                c.drawLine(W - MARGIN, BAND + 12, W - MARGIN, y, line);

                p.setColor(0xFF6E7570);
                p.setTextSize(8);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("صفحة " + pageNo, W / 2f, H - 14, p);
                p.setTextAlign(Paint.Align.LEFT);
                c.drawText(APP, MARGIN, H - 14, p);

                doc.finishPage(page);
                if (idx >= rows.size()) break;
                pageNo++;
                if (pageNo > 200) break;
            }
        } finally {
            if (logo != null) logo.recycle();
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        doc.writeTo(bos);
        doc.close();
        return bos.toByteArray();
    }

    static byte[] simple(Context ctx, String title, String sub, List<String> lines) throws IOException {
        int W = PORTRAIT_W, H = PORTRAIT_H;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface reg = Typeface.create("sans-serif", Typeface.NORMAL);
        Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);
        Bitmap logo = loadLogo(ctx);
        String generated = "تاريخ التقرير: " + DateU.fmtFull(DateU.today()) + " — " + DateU.timeAr(nowMinutes());
        PdfDocument doc = new PdfDocument();
        int pageNo = 1, idx = 0;
        try {
            while (true) {
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(W, H, pageNo).create();
                PdfDocument.Page page = doc.startPage(info);
                Canvas c = page.getCanvas();
                drawBand(c, W, logo, title, sub, generated, p, reg, bold);
                float y = BAND + 22;
                while (idx < lines.size() && y < H - MARGIN - 20) {
                    String s = lines.get(idx);
                    boolean head2 = s.startsWith("#");
                    p.setTypeface(head2 ? bold : reg);
                    p.setColor(head2 ? 0xFF1B3B2F : 0xFF1F2320);
                    p.setTextSize(head2 ? 12 : 10);
                    p.setTextAlign(Paint.Align.RIGHT);
                    c.drawText(fit(head2 ? s.substring(1) : s, p, W - 2 * MARGIN), W - MARGIN, y, p);
                    y += head2 ? 21 : 15;
                    idx++;
                }
                p.setColor(0xFF6E7570);
                p.setTextSize(8);
                p.setTextAlign(Paint.Align.CENTER);
                c.drawText("صفحة " + pageNo, W / 2f, H - 14, p);
                p.setTextAlign(Paint.Align.LEFT);
                c.drawText(APP, MARGIN, H - 14, p);
                doc.finishPage(page);
                if (idx >= lines.size()) break;
                pageNo++;
                if (pageNo > 200) break;
            }
        } finally {
            if (logo != null) logo.recycle();
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        doc.writeTo(bos);
        doc.close();
        return bos.toByteArray();
    }

    /** رأس الصفحة: الشعار يميناً، عنوان التقرير واسم التطبيق تحته، والتاريخ يساراً. */
    private static void drawBand(Canvas c, int W, Bitmap logo, String title, String sub, String generated,
                                 Paint p, Typeface reg, Typeface bold) {
        Paint band = new Paint();
        band.setColor(0xFF1B3B2F);
        c.drawRect(0, 0, W, BAND, band);

        float textRight = W - MARGIN;
        if (logo != null) {
            float top = (BAND - LOGO) / 2f;
            RectF dst = new RectF(W - MARGIN - LOGO, top, W - MARGIN, top + LOGO);
            Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            c.drawBitmap(logo, null, dst, bp);
            textRight = W - MARGIN - LOGO - 8;
        }

        float maxText = textRight - MARGIN - 130;
        p.setTypeface(bold);
        p.setColor(Color.WHITE);
        p.setTextSize(15);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText(fit(title, p, maxText), textRight, 26, p);

        p.setTypeface(reg);
        p.setColor(0xFFC8A24A);
        p.setTextSize(9);
        c.drawText(APP, textRight, 43, p);

        p.setColor(0xCCFFFFFF);
        p.setTextSize(8.5f);
        c.drawText(fit(sub, p, textRight - MARGIN), textRight, 60, p);

        p.setColor(0xCCFFFFFF);
        p.setTextSize(8);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText(generated, MARGIN, 60, p);

        Paint gold = new Paint();
        gold.setColor(0xFFC8A24A);
        c.drawRect(0, BAND - 2, W, BAND, gold);
    }

    private static Bitmap loadLogo(Context ctx) {
        try {
            return BitmapFactory.decodeResource(ctx.getResources(), R.drawable.emblem);
        } catch (Exception e) {
            return null;
        }
    }

    private static int nowMinutes() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
    }

    /** يصغّر حجم الخط تدريجياً حتى يدخل النص في عرض العمود قبل اللجوء إلى القص. */
    private static float sizeToFit(Paint p, String s, float maxW, float start, float min) {
        if (s == null) return start;
        float size = start;
        p.setTextSize(size);
        while (size > min && p.measureText(s) > maxW) {
            size -= 0.3f;
            p.setTextSize(size);
        }
        return size;
    }

    private static String fit(String s, Paint p, float maxW) {
        if (s == null) return "";
        if (maxW < 10) return "";
        if (p.measureText(s) <= maxW) return s;
        String t = s;
        while (t.length() > 1 && p.measureText(t + "…") > maxW) t = t.substring(0, t.length() - 1);
        return t + "…";
    }
}
