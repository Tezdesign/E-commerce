package com.ecommerce.paiement.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/**
 * Generateur PDF minimal (une page, police Helvetica), sans dependance externe.
 * Suffisant pour une facture de demonstration.
 */
public final class PdfSimple {

    private static final Charset WIN_ANSI = Charset.forName("windows-1252");

    private PdfSimple() {
    }

    public static byte[] generer(List<String> lignes) {
        StringBuilder flux = new StringBuilder("BT\n/F1 12 Tf\n14 TL\n50 790 Td\n");
        boolean premiere = true;
        for (String ligne : lignes) {
            if (premiere) {
                flux.append("/F1 16 Tf\n");
            }
            flux.append('(').append(echapper(ligne)).append(") Tj T*\n");
            if (premiere) {
                flux.append("/F1 12 Tf\n");
                premiere = false;
            }
        }
        flux.append("ET\n");
        byte[] contenu = flux.toString().getBytes(WIN_ANSI);

        List<byte[]> objets = new ArrayList<>();
        objets.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        objets.add(ascii("<< /Type /Pages /Kids [3 0 R] /Count 1 >>"));
        objets.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                + "/Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>"));
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        stream.writeBytes(ascii("<< /Length " + contenu.length + " >>\nstream\n"));
        stream.writeBytes(contenu);
        stream.writeBytes(ascii("endstream"));
        objets.add(stream.toByteArray());
        objets.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(ascii("%PDF-1.4\n"));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objets.size(); i++) {
            offsets.add(out.size());
            out.writeBytes(ascii((i + 1) + " 0 obj\n"));
            out.writeBytes(objets.get(i));
            out.writeBytes(ascii("\nendobj\n"));
        }
        int debutXref = out.size();
        StringBuilder xref = new StringBuilder("xref\n0 " + (objets.size() + 1) + "\n0000000000 65535 f \n");
        for (int offset : offsets) {
            xref.append(String.format("%010d 00000 n \n", offset));
        }
        xref.append("trailer\n<< /Size ").append(objets.size() + 1).append(" /Root 1 0 R >>\n")
                .append("startxref\n").append(debutXref).append("\n%%EOF\n");
        out.writeBytes(ascii(xref.toString()));
        return out.toByteArray();
    }

    private static String echapper(String texte) {
        return texte.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    private static byte[] ascii(String s) {
        return s.getBytes(WIN_ANSI);
    }
}
