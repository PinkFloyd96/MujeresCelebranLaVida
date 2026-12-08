package com.ong.desktop.servicios;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.FileOutputStream;
import java.util.List;

public class Exportador {

    /**
     * Exporta una lista de filas a un archivo Excel (.xlsx).
     * @param rutaArchivo Ruta completa del archivo a crear
     * @param titulo Título de la hoja
     * @param encabezados Lista de encabezados de columnas
     * @param filas Lista de filas (cada fila es un array de Strings)
     */
    public static void exportarExcel(String rutaArchivo, String titulo, String[] encabezados, List<String[]> filas) throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet hoja = workbook.createSheet(org.apache.poi.ss.util.WorkbookUtil.createSafeSheetName(titulo));

            // Estilo del encabezado
            CellStyle estiloHeader = workbook.createCellStyle();
            Font fuenteHeader = workbook.createFont();
            fuenteHeader.setBold(true);
            fuenteHeader.setColor(IndexedColors.WHITE.getIndex());
            estiloHeader.setFont(fuenteHeader);
            estiloHeader.setFillForegroundColor(IndexedColors.PINK.getIndex());
            estiloHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            // Crear encabezados
            Row filaHeader = hoja.createRow(0);
            for (int i = 0; i < encabezados.length; i++) {
                Cell celda = filaHeader.createCell(i);
                celda.setCellValue(encabezados[i]);
                celda.setCellStyle(estiloHeader);
            }

            // Crear filas de datos
            int numFila = 1;
            for (String[] fila : filas) {
                Row filaDatos = hoja.createRow(numFila++);
                for (int i = 0; i < fila.length; i++) {
                    Cell celda = filaDatos.createCell(i);
                    celda.setCellValue(fila[i] != null ? fila[i] : "");
                }
            }

            // Ajustar ancho de columnas
            for (int i = 0; i < encabezados.length; i++) {
                hoja.autoSizeColumn(i);
                hoja.setColumnWidth(i, Math.min(hoja.getColumnWidth(i)+512, 64*256));
            }

            // Guardar
            try (FileOutputStream out = new FileOutputStream(rutaArchivo)) {
                workbook.write(out);
            }
        }
    }

    /**
     * Exporta una lista de filas a un archivo PDF.
     */
    public static void exportarPDF(String rutaArchivo, String titulo, String[] encabezados, List<String[]> filas) throws Exception {
        try (PDDocument doc = new PDDocument()) {
            var normal=PDType1Font.HELVETICA; var negrita=PDType1Font.HELVETICA_BOLD;
            float ancho=841.89f, alto=595.28f, margen=32f, paso=(ancho-2*margen)/Math.max(1,encabezados.length);
            PDPageContentStream cs=null;
            float y=0;
            int pagina=0;
            try {
                for(int i=-1;i<filas.size();i++) {
                    String[] fila=i<0?new String[encabezados.length]:filas.get(i);
                    java.util.List<java.util.List<String>> lineas=new java.util.ArrayList<>();
                    int n=1;
                    for(int c=0;c<encabezados.length;c++) {
                        var l=envolver(c<fila.length?fila[c]:"",normal,9,paso-8); lineas.add(l); n=Math.max(n,l.size());
                    }
                    // Split long notes across pages without clipping.
                    for(int offset=0;offset<n;) {
                        if(cs==null || y<60) {
                            if(cs!=null) cs.close(); cs=null;
                            PDPage page=new PDPage(new org.apache.pdfbox.pdmodel.common.PDRectangle(ancho,alto)); doc.addPage(page);
                            cs=new PDPageContentStream(doc,page); pagina++;
                            escribir(cs,negrita,14,margen,alto-32,envolver(titulo,negrita,14,ancho-2*margen).get(0));
                            escribir(cs,normal,9,margen,alto-48,"Mujeres Celebran la Vida | Página "+pagina);
                            int h=1;
                            for(int c=0;c<encabezados.length;c++) { var ls=envolver(encabezados[c],negrita,9,paso-8); h=Math.max(h,ls.size()); for(int j=0;j<ls.size();j++) escribir(cs,negrita,9,margen+c*paso,alto-76-j*12,ls.get(j)); }
                            y=alto-76-h*12-8;
                        }
                        if(i<0) break;
                        int disponibles=Math.max(1,(int)((y-50)/12)); int bloque=Math.min(n-offset,disponibles);
                        for(int c=0;c<lineas.size();c++) for(int j=0;j<bloque && offset+j<lineas.get(c).size();j++) escribir(cs,normal,9,margen+c*paso,y-j*12,lineas.get(c).get(offset+j));
                        y-=bloque*12+5; offset+=bloque;
                    }
                }
            } finally { if(cs!=null) cs.close(); }
            doc.save(rutaArchivo);
        }
    }
    private static String textoPDF(String valor,PDType1Font fuente) {
        if(valor==null)return "";
        StringBuilder b=new StringBuilder();
        valor.codePoints().forEach(cp->{String c=new String(Character.toChars(cp));if(Character.isISOControl(cp)) {b.append(' ');return;} try {fuente.encode(c);b.append(c);}catch(Exception e){b.append('?');}});
        return b.toString();
    }
    private static java.util.List<String> envolver(String valor,PDType1Font fuente,float tam,float ancho) throws java.io.IOException {
        var resultado=new java.util.ArrayList<String>(); StringBuilder linea=new StringBuilder();
        String texto=textoPDF(valor,fuente);
        for(String palabra:texto.split("\\s+")) {
            String candidato=linea.length()==0?palabra:linea+" "+palabra;
            if(fuente.getStringWidth(candidato)*tam/1000<=ancho) {linea.setLength(0);linea.append(candidato);continue;}
            if(linea.length()>0){resultado.add(linea.toString());linea.setLength(0);}
            for(int i=0;i<palabra.length();i++){char c=palabra.charAt(i);if(linea.length()>0&&fuente.getStringWidth(linea.toString()+c)*tam/1000>ancho){resultado.add(linea.toString());linea.setLength(0);}linea.append(c);}
        }
        if(linea.length()>0||resultado.isEmpty())resultado.add(linea.toString());return resultado;
    }
    private static void escribir(PDPageContentStream cs,PDType1Font fuente,float tam,float x,float y,String texto)throws java.io.IOException {
        cs.beginText();cs.setFont(fuente,tam);cs.newLineAtOffset(x,y);cs.showText(texto);cs.endText();
    }
}
