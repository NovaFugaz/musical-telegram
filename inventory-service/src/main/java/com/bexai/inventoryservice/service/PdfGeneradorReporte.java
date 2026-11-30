package com.bexai.inventoryservice.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.bexai.inventoryservice.dto.SeccionReporte;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

@Component
public class PdfGeneradorReporte {

    private static final Locale LOCALE_CL = Locale.of("es", "CL");
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Color COLOR_PRIMARIO = new Color(0x1F, 0x3A, 0x5F);
    private static final Color COLOR_ZEBRA = new Color(0xF2, 0xF5, 0xF9);
    private static final Color COLOR_BORDE = new Color(0xD0, 0xD7, 0xE2);
    private static final Color COLOR_GRIS = new Color(0x6B, 0x72, 0x80);

    private static final Font FUENTE_TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, Font.NORMAL, COLOR_PRIMARIO);
    private static final Font FUENTE_SUBTITULO = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.NORMAL, COLOR_GRIS);
    private static final Font FUENTE_SECCION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, Font.NORMAL, COLOR_PRIMARIO);
    private static final Font FUENTE_HEADER = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Font.NORMAL, Color.WHITE);
    private static final Font FUENTE_CELDA = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.NORMAL, Color.BLACK);
    private static final Font FUENTE_VACIO = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, Font.NORMAL, COLOR_GRIS);
    private static final Font FUENTE_PIE = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, COLOR_GRIS);

    public byte[] generar(String titulo, LocalDateTime generadoEn, List<SeccionReporte> secciones) {
        NumberFormat enteros = NumberFormat.getIntegerInstance(LOCALE_CL);
        NumberFormat decimales = NumberFormat.getNumberInstance(LOCALE_CL);
        decimales.setMinimumFractionDigits(2);
        decimales.setMaximumFractionDigits(2);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.A4.rotate(), 36, 36, 40, 50);

        try {
            PdfWriter writer = PdfWriter.getInstance(documento, out);
            writer.setPageEvent(new PiePagina());
            documento.addTitle(titulo);
            documento.addCreator("BexAI Inventario");
            documento.open();

            documento.add(portada(titulo, generadoEn));

            for (int i = 0; i < secciones.size(); i++) {
                if (i > 0) {
                    documento.newPage();
                }
                agregarSeccion(documento, secciones.get(i), enteros, decimales);
            }

            documento.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("No se pudo generar el archivo PDF", e);
        }
        return out.toByteArray();
    }

    private Paragraph portada(String titulo, LocalDateTime generadoEn) {
        Paragraph p = new Paragraph(titulo, FUENTE_TITULO);
        p.add(Chunk.NEWLINE);
        p.add(new Chunk("Generado el " + generadoEn.format(FORMATO_FECHA), FUENTE_SUBTITULO));
        p.setSpacingAfter(14);
        return p;
    }

    private void agregarSeccion(Document documento, SeccionReporte seccion,
            NumberFormat enteros, NumberFormat decimales) throws DocumentException {

        Paragraph encabezado = new Paragraph(seccion.getTitulo(), FUENTE_SECCION);
        encabezado.setSpacingBefore(6);
        encabezado.setSpacingAfter(8);
        documento.add(encabezado);

        if (seccion.getFilas() == null || seccion.getFilas().isEmpty()) {
            documento.add(new Paragraph("Sin datos para mostrar", FUENTE_VACIO));
            return;
        }

        int columnas = seccion.getEncabezados().length;
        PdfPTable tabla = new PdfPTable(columnas);
        tabla.setWidthPercentage(columnas <= 3 ? 55 : 100);
        tabla.setHorizontalAlignment(Element.ALIGN_LEFT);
        tabla.setHeaderRows(1);

        for (String h : seccion.getEncabezados()) {
            tabla.addCell(celdaEncabezado(h));
        }

        int indice = 0;
        for (Object[] fila : seccion.getFilas()) {
            Color fondo = (indice++ % 2 == 1) ? COLOR_ZEBRA : Color.WHITE;
            for (int c = 0; c < columnas; c++) {
                Object valor = (c < fila.length) ? fila[c] : null;
                tabla.addCell(celdaDato(valor, fondo, enteros, decimales));
            }
        }
        documento.add(tabla);
    }

    private PdfPCell celdaEncabezado(String texto) {
        PdfPCell celda = new PdfPCell(new Phrase(texto, FUENTE_HEADER));
        celda.setBackgroundColor(COLOR_PRIMARIO);
        celda.setBorderColor(COLOR_PRIMARIO);
        celda.setPadding(6);
        celda.setHorizontalAlignment(Element.ALIGN_CENTER);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return celda;
    }

    private PdfPCell celdaDato(Object valor, Color fondo, NumberFormat enteros, NumberFormat decimales) {
        boolean numerico = valor instanceof Number;
        String texto;
        if (valor == null) {
            texto = "";
        } else if (valor instanceof Double || valor instanceof Float || valor instanceof BigDecimal) {
            texto = decimales.format(valor);
        } else if (numerico) {
            texto = enteros.format(valor);
        } else {
            texto = valor.toString();
        }

        PdfPCell celda = new PdfPCell(new Phrase(texto, FUENTE_CELDA));
        celda.setBackgroundColor(fondo);
        celda.setBorderColor(COLOR_BORDE);
        celda.setPadding(5);
        celda.setHorizontalAlignment(numerico ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return celda;
    }

    private static class PiePagina extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter writer, Document documento) {
            PdfContentByte cb = writer.getDirectContent();
            float y = documento.bottom() - 18;
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                    new Phrase("BexAI Inventario · Reporte gerencial", FUENTE_PIE), documento.left(), y, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT,
                    new Phrase("Página " + writer.getPageNumber(), FUENTE_PIE), documento.right(), y, 0);
        }
    }
}
