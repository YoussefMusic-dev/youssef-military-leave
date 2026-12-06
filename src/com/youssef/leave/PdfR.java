package com.youssef.leave;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/** توليد تقارير PDF عربية باتجاه من اليمين لليسار. */
class PdfR {
    private static final int PORTRAIT_W = 595, PORTRAIT_H = 842;
    private static final int LAND_W = 842, LAND_H = 595;
    private static final float MARGIN = 22;

    static byte[] build(String title, String sub, String[] headers, List<String[]> rows,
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
        Paint band = new Paint();
        Paint line = new Paint();
        line.setColor(0xFFD8D7CE);
        line.setStrokeWidth(0.7f);
        Paint zebra = new Paint();
        zebra.setColor(0xFFF7F6F1);

        Typeface reg = Typeface.create("sans-serif", Typeface.NORMAL);
        Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);

        PdfDocument doc = new PdfDocument();
        int pageNo = 1;
        int idx = 0;
        String generated = "تم الإنشاء: " + DateU.fmtFull(DateU.today()) + " " + DateU.timeAr(nowMinutes());

        while (true) {
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(W, H, pageNo).create();
            PdfDocument.Page page = doc.startPage(info);
            Canvas c = page.getCanvas();

            band.setColor(0xFF1B3B2F);
            c.drawRect(0, 0, W, 66, band);
            p.setTypeface(bold);
            p.setColor(Color.WHITE);
            p.setTextSize(17);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(title, W - MARGIN, 30, p);
            p.setTypeface(reg);
            p.setColor(0xFFC8A24A);
            p.setTextSize(10.5f);
            c.drawText(sub, W - MARGIN, 48, p);
            p.setColor(0xCCFFFFFF);
            p.setTextSize(8.5f);
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText(generated, MARGIN, 48, p);

            float y = 84;
            // رأس الجدول
            Paint head = new Paint();
            head.setColor(0xFF24483A);
            c.drawRect(MARGIN, y, W - MARGIN, y + 22, head);
            p.setTypeface(bold);
            p.setColor(Color.WHITE);
            p.setTextSize(8.8f);
            p.setTextAlign(Paint.Align.RIGHT);
            for (int i = 0; i < headers.length; i++) {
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
                    c.drawText(fit(t, p, colW[i] - 8), rightEdge[i] - 4, y + 13, p);
                }
                c.drawLine(MARGIN, y + rowH, W - MARGIN, y + rowH, line);
                y += rowH;
                idx++;
            }

            // خطوط الأعمدة
            for (int i = 0; i < headers.length; i++) {
                c.drawLine(rightEdge[i] - colW[i], 84, rightEdge[i] - colW[i], y, line);
            }
            c.drawLine(W - MARGIN, 84, W - MARGIN, y, line);

            p.setColor(0xFF6E7570);
            p.setTextSize(8);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("صفحة " + pageNo, W / 2f, H - 14, p);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText("إدارة الأذونات والخوارج", W - MARGIN, H - 14, p);

            doc.finishPage(page);
            if (idx >= rows.size()) break;
            pageNo++;
            if (pageNo > 200) break;
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        doc.writeTo(bos);
        doc.close();
        return bos.toByteArray();
    }

    static byte[] simple(String title, String sub, List<String> lines) throws IOException {
        int W = PORTRAIT_W, H = PORTRAIT_H;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Typeface reg = Typeface.create("sans-serif", Typeface.NORMAL);
        Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);
        PdfDocument doc = new PdfDocument();
        int pageNo = 1, idx = 0;
        while (true) {
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(W, H, pageNo).create();
            PdfDocument.Page page = doc.startPage(info);
            Canvas c = page.getCanvas();
            Paint band = new Paint();
            band.setColor(0xFF1B3B2F);
            c.drawRect(0, 0, W, 66, band);
            p.setTypeface(bold);
            p.setColor(Color.WHITE);
            p.setTextSize(17);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(title, W - MARGIN, 30, p);
            p.setTypeface(reg);
            p.setColor(0xFFC8A24A);
            p.setTextSize(10.5f);
            c.drawText(sub, W - MARGIN, 48, p);
            float y = 90;
            while (idx < lines.size() && y < H - MARGIN - 20) {
                String s = lines.get(idx);
                boolean head = s.startsWith("#");
                p.setTypeface(head ? bold : reg);
                p.setColor(head ? 0xFF1B3B2F : 0xFF1F2320);
                p.setTextSize(head ? 12 : 10);
                c.drawText(fit(s.startsWith("#") ? s.substring(1) : s, p, W - 2 * MARGIN), W - MARGIN, y, p);
                y += head ? 20 : 15;
                idx++;
            }
            p.setColor(0xFF6E7570);
            p.setTextSize(8);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("صفحة " + pageNo, W / 2f, H - 14, p);
            doc.finishPage(page);
            if (idx >= lines.size()) break;
            pageNo++;
            if (pageNo > 200) break;
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        doc.writeTo(bos);
        doc.close();
        return bos.toByteArray();
    }

    private static int nowMinutes() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
    }

    private static String fit(String s, Paint p, float maxW) {
        if (s == null) return "";
        if (p.measureText(s) <= maxW) return s;
        String t = s;
        while (t.length() > 1 && p.measureText(t + "…") > maxW) t = t.substring(0, t.length() - 1);
        return t + "…";
    }
}
