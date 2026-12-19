package pe.preu.javaapp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Libro OOXML de una hoja. Cada valor de origen se escribe como texto, nunca como fórmula. */
final class RosterWorkbook {
    private RosterWorkbook() {}
    private static final String NS="http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    private static final String REL="http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    private static final String[] COLUMNS={"N.º","Código","Apellidos","Nombres","Área","Grado","Sede","Ciclo","Modalidad","Salón","Turno"};
    private static final int[] WIDTH={9,22,32,30,22,12,15,33,22,23,18};
    static String area(Map<String,Object> row){
        String value=Objects.toString(row.get("area"),"").strip();
        return value.isEmpty()?"Sin área":value;
    }
    private static String xml(String value){
        return value.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]","")
            .replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }
    private static void text(StringBuilder out,String ref,int style,Object value){
        out.append("<c r=\"").append(ref).append("\" s=\"").append(style)
            .append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
            .append(xml(Objects.toString(value,""))).append("</t></is></c>");
    }
    private static void put(ZipOutputStream zip,String file,String body) throws IOException{
        zip.putNextEntry(new ZipEntry(file));
        zip.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"+body).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
    static byte[] create(List<Map<String,Object>> rows,LocalDate date)throws IOException{
        var bytes=new ByteArrayOutputStream();
        try(var zip=new ZipOutputStream(bytes)){
            put(zip,"[Content_Types].xml","""
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                 <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                 <Default Extension="xml" ContentType="application/xml"/>
                 <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                 <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                 <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>""");
            String start="<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">";
            String relation="<Relationship Id=\"rId1\" Type=\""+REL+"/";
            put(zip,"_rels/.rels",start+relation+"officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            put(zip,"xl/_rels/workbook.xml.rels",start+relation+"worksheet\" Target=\"worksheets/sheet1.xml\"/>"+
                "<Relationship Id=\"rId2\" Type=\""+REL+"/styles\" Target=\"styles.xml\"/></Relationships>");
            put(zip,"xl/workbook.xml","<workbook xmlns=\""+NS+"\" xmlns:r=\""+REL+"\"><sheets>"+
                "<sheet name=\"Matriculados\" sheetId=\"1\" r:id=\"rId1\"/></sheets>"+
                "<definedNames><definedName name=\"_xlnm.Print_Titles\" localSheetId=\"0\">Matriculados!$1:$3</definedName></definedNames></workbook>");
            put(zip,"xl/styles.xml",styles());
            put(zip,"xl/worksheets/sheet1.xml",sheet(rows,date));
        }
        return bytes.toByteArray();
    }
    private static String sheet(List<Map<String,Object>> rows,LocalDate date){
        var out=new StringBuilder("<worksheet xmlns=\""+NS+"\"><sheetPr><pageSetUpPr fitToPage=\"1\"/></sheetPr>");
        out.append("<sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\"><pane ySplit=\"3\" topLeftCell=\"A4\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews><cols>");
        for(int i=0;i<WIDTH.length;i++)out.append("<col min=\"").append(i+1).append("\" max=\"").append(i+1).append("\" width=\"").append(WIDTH[i]).append("\" customWidth=\"1\"/>");
        out.append("</cols><sheetData><row r=\"1\" ht=\"32\" customHeight=\"1\">");
        text(out,"A1",1,"Academia Preuniversitaria PreU   /   Estudiantes matriculados");
        out.append("</row><row r=\"2\" ht=\"24\" customHeight=\"1\">");
        var areas=rows.stream().map(RosterWorkbook::area).distinct().toList();
        text(out,"A2",2,date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+"    ·    "+rows.size()+(rows.size()==1?" matrícula validada":" matrículas validadas")+"    ·    "+String.join(" / ",areas));
        out.append("</row><row r=\"3\" ht=\"25\" customHeight=\"1\">");
        for(int i=0;i<COLUMNS.length;i++)text(out,""+(char)('A'+i)+3,3,COLUMNS[i]);
        out.append("</row>");
        int n=3;
        for(var row:rows){
            n++;
            int style=n%2==0?4:5;
            out.append("<row r=\"").append(n).append("\" ht=\"23\" customHeight=\"1\"><c r=\"A").append(n)
                .append("\" s=\"").append(style).append("\"><v>").append(n-3).append("</v></c>");
            String shift=switch(Objects.toString(row.get("turno"),"")){
                case "MAÑANA" -> "Mañana";case "TARDE" -> "Tarde";case "COMPLETO" -> "Completo";default -> Objects.toString(row.get("turno"),"");
            };
            Object[] cells={row.get("codigo"),row.get("apellidos"),row.get("nombres"),area(row),row.get("grado"),
                    row.get("sede"),row.get("ciclo")+" #"+row.get("ciclo_id"),row.get("modalidad"),row.get("salon"),shift};
            for(int i=0;i<cells.length;i++)text(out,""+(char)('B'+i)+n,style,cells[i]);
            out.append("</row>");
        }
        return out.append("</sheetData><autoFilter ref=\"A3:K").append(n).append("\"/>")
            .append("<mergeCells count=\"2\"><mergeCell ref=\"A1:K1\"/><mergeCell ref=\"A2:K2\"/></mergeCells>")
            .append("<pageMargins left=\"0.3\" right=\"0.3\" top=\"0.5\" bottom=\"0.5\" header=\"0.2\" footer=\"0.2\"/>")
            .append("<pageSetup paperSize=\"9\" orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/></worksheet>").toString();
    }
    private static String styles(){
        var out=new StringBuilder("<styleSheet xmlns=\""+NS+"\">");
        out.append("""
            <fonts count="3">
              <font><sz val="11"/><color rgb="FF15254D"/><name val="Calibri"/></font>
              <font><b/><sz val="16"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
              <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
            </fonts><fills count="6"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>""");
        for(String hex:List.of("211C52","FFE6AB","3B3682","EFF4FA"))out.append("<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF").append(hex).append("\"/><bgColor indexed=\"64\"/></patternFill></fill>");
        out.append("</fills><borders count=\"1\"><border/></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"6\">");
        for(int[] style:new int[][]{{0,0},{1,2},{0,3},{2,4},{0,0},{0,5}})
            out.append("<xf xfId=\"0\" numFmtId=\"0\" fontId=\"").append(style[0]).append("\" fillId=\"").append(style[1])
            .append("\" borderId=\"0\" applyFill=\"1\" applyFont=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\" horizontal=\"left\" indent=\"1\"/></xf>");
        return out.append("</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>").toString();
    }
}
