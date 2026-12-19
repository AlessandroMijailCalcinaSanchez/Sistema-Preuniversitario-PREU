package pe.preu.javaapp;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

class RosterWorkbookTest {
    @Test void workbookCanBeReadAndKeepsTextAsText() throws Exception {
        Map<String,Object> row=Map.of("codigo","00120","apellidos","Muñoz & Díaz",
            "nombres","=Ejemplo <Ana>","area","  Ingenierías  ","ciclo","Verano","ciclo_id",3,"turno","MAÑANA");
        var bytes=RosterWorkbook.create(List.of(row),LocalDate.of(2026,12,14));
        var parser=DocumentBuilderFactory.newInstance().newDocumentBuilder();
        Document sheet=null;
        int entries=0;
        try(var archive=new ZipInputStream(new ByteArrayInputStream(bytes))){
            for(var file=archive.getNextEntry();file!=null;file=archive.getNextEntry()){
                var xml=parser.parse(new ByteArrayInputStream(archive.readAllBytes()));
                if(file.getName().equals("xl/worksheets/sheet1.xml"))sheet=xml;
                entries++;
            }
        }
        assertEquals(6,entries);
        assertNotNull(sheet);
        assertEquals(0,sheet.getElementsByTagName("f").getLength());
        assertEquals("A3:K4",sheet.getElementsByTagName("autoFilter").item(0).getAttributes().getNamedItem("ref").getNodeValue());
        assertEquals("A4",sheet.getElementsByTagName("pane").item(0).getAttributes().getNamedItem("topLeftCell").getNodeValue());
        var data=sheet.getElementsByTagName("row").item(3).getChildNodes();
        assertEquals("00120",data.item(1).getTextContent());
        assertEquals("Muñoz & Díaz",data.item(2).getTextContent());
        assertEquals("=Ejemplo <Ana>",data.item(3).getTextContent());
        assertEquals("inlineStr",data.item(3).getAttributes().getNamedItem("t").getNodeValue());
        assertEquals("Ingenierías",data.item(4).getTextContent());
        assertEquals("Mañana",data.item(10).getTextContent());
    }
    @Test void emptyAreaIsFilterable(){
        assertEquals("Sin área",RosterWorkbook.area(Map.of()));
        assertEquals("Sin área",RosterWorkbook.area(Map.of("area","   ")));
    }
    @Test void scheduleAndExportMenusAreSeparate(){
        AccessRules.MENUS.forEach((role,menus)->{
            boolean manager=role.equals(AccessRules.ADMIN)||role.equals(AccessRules.SECRETARIA);
            for(String name:List.of("Horarios","Asignar cursos","Exportar Excel"))
                assertEquals(manager,menus.contains(name));
        });
    }
}
