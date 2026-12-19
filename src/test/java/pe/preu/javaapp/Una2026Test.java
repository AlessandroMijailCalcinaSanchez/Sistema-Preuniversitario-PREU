package pe.preu.javaapp;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class Una2026Test {
    @Test void officialMaximumMatchesInstitutionalTable(){
        for(String area:List.of("Ingenierías","Biomédicas","Sociales")){
            var full=Una2026.allocate(area,60);
            assertEquals(60,full.size());
            assertEquals(0,Una2026.maximum(full).compareTo(new BigDecimal("3000")));
            for(int q=1;q<=60;q++){
                var partial=Una2026.allocate(area,q);
                assertEquals(q,partial.size());
                assertTrue(Una2026.maximum(partial).compareTo(new BigDecimal("3000"))<=0);
            }
        }
    }
    @Test void outsideMaximumRejected(){
        assertThrows(IllegalArgumentException.class,()->Una2026.allocate("Ingenierías",61));
        assertThrows(IllegalArgumentException.class,()->Una2026.allocate("Ingenierías",0));
        assertThrows(IllegalArgumentException.class,()->Una2026.allocate("Otra área",1));
    }
}
