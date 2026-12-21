package com.b9lounge.service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal dependency-free PDF writer (Helvetica, A4) for report/bill exports.
 * Produces a valid PDF 1.4 document with A4 pages and plain text lines.
 */
public final class PdfWriter {

    private PdfWriter() {
    }

    private static final int LINES_PER_PAGE = 55;
    private static final int LEFT_MARGIN = 40;
    private static final int TOP_Y = 800;
    private static final int LINE_HEIGHT = 13;

    private static String escape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '\\') sb.append("\\\\");
            else if (c == '(') sb.append("\\(");
            else if (c == ')') sb.append("\\)");
            else if (c >= 32 && c <= 126) sb.append(c);
            else if (c == '\u20B9') sb.append("Rs.");
            else sb.append('?');
        }
        return sb.toString();
    }

    public static byte[] build(String title, List<String> lines) {
        List<List<String>> pages = new ArrayList<>();
        List<String> all = new ArrayList<>();
        if (title != null) {
            all.add(title);
            all.add("");
        }
        if (lines != null) all.addAll(lines);
        if (all.isEmpty()) all.add(" ");
        for (int i = 0; i < all.size(); i += LINES_PER_PAGE) {
            pages.add(all.subList(i, Math.min(i + LINES_PER_PAGE, all.size())));
        }

        StringBuilder out = new StringBuilder();
        List<Integer> offsets = new ArrayList<>();
        out.append("%PDF-1.4\n");
        // Object 1: Catalog, 2: Pages, 3: Font
        offsets.add(out.length()); // placeholder for obj 1
        out.append("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
        offsets.add(out.length());
        StringBuilder kids = new StringBuilder();
        int totalObjs = 3 + pages.size() * 2;
        int firstPageObj = 4;
        for (int p = 0; p < pages.size(); p++) {
            int pageObj = firstPageObj + p * 2;
            if (p > 0) kids.append(' ');
            kids.append(pageObj).append(" 0 R");
        }
        out.append("2 0 obj\n<< /Type /Pages /Kids [").append(kids).append("] /Count ").append(pages.size()).append(" >>\nendobj\n");
        offsets.add(out.length());
        out.append("3 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n");

        for (int p = 0; p < pages.size(); p++) {
            int pageObj = firstPageObj + p * 2;
            int contentObj = pageObj + 1;
            offsets.add(out.length());
            out.append(pageObj).append(" 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] ")
                    .append("/Resources << /Font << /F1 3 0 R >> >> /Contents ").append(contentObj).append(" 0 R >>\nendobj\n");

            StringBuilder content = new StringBuilder();
            int y = TOP_Y;
            List<String> pageLines = pages.get(p);
            for (int i = 0; i < pageLines.size(); i++) {
                String line = pageLines.get(i);
                boolean header = p == 0 && (i == 0);
                content.append("BT /").append(header ? "F1 14" : "F1 9").append(" Tf ")
                        .append(LEFT_MARGIN).append(' ').append(y).append(" Td (")
                        .append(escape(line)).append(") Tj ET\n");
                y -= header ? LINE_HEIGHT + 8 : LINE_HEIGHT;
            }
            // Footer page number
            content.append("BT /F1 8 Tf ").append(LEFT_MARGIN).append(" 20 Td (Page ").append(p + 1).append(" of ")
                    .append(pages.size()).append("  |  THE B9 LOUNGE) Tj ET\n");
            byte[] contentBytes = content.toString().getBytes(StandardCharsets.ISO_8859_1);
            offsets.add(out.length());
            out.append(contentObj).append(" 0 obj\n<< /Length ").append(contentBytes.length).append(" >>\nstream\n")
                    .append(content).append("endstream\nendobj\n");
        }

        int xrefPos = out.length();
        out.append("xref\n0 ").append(totalObjs + 1).append("\n");
        out.append("0000000000 65535 f \n");
        // We must have offsets for objects 1..totalObjs in order.
        // Build ordered offsets list: object 1 offset was recorded first, etc.
        // Simpler: recompute by scanning.
        String doc = out.toString();
        StringBuilder xref = new StringBuilder();
        for (int obj = 1; obj <= totalObjs; obj++) {
            int idx = doc.indexOf("\n" + obj + " 0 obj");
            int off = idx < 0 ? 0 : idx + 1;
            xref.append(String.format("%010d 00000 n \n", off));
        }
        out.setLength(0);
        out.append(doc).append(xref)
                .append("trailer\n<< /Size ").append(totalObjs + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xrefPos).append("\n%%EOF");
        return out.toString().getBytes(StandardCharsets.ISO_8859_1);
    }
}
