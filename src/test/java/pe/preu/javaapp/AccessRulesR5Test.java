package pe.preu.javaapp;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccessRulesR5Test {
    @Test void roleMenusRemainExact(){
        assertEquals(15,AccessRules.MENUS.get(AccessRules.ADMIN).size());
        assertEquals(16,AccessRules.MENUS.get(AccessRules.SECRETARIA).size());
        assertEquals(5,AccessRules.MENUS.get(AccessRules.AUXILIAR).size());
        assertEquals(5,AccessRules.MENUS.get(AccessRules.DOCENTE).size());
        assertEquals(6,AccessRules.MENUS.get(AccessRules.ESTUDIANTE).size());
    }
    @Test void rosterVisibility(){ AccessRules.MENUS.forEach((role,items)->assertEquals(role.equals(AccessRules.ADMIN)||role.equals(AccessRules.SECRETARIA),items.contains("Matriculados"))); }
    @Test void operationalRestrictionsHold(){
        assertFalse(AccessRules.canMarkAttendance(AccessRules.ADMIN));
        assertFalse(AccessRules.canMarkAttendance(AccessRules.DOCENTE));
        assertTrue(AccessRules.canMarkAttendance(AccessRules.SECRETARIA));
        assertTrue(AccessRules.canMarkAttendance(AccessRules.AUXILIAR));
        assertTrue(AccessRules.canValidateAuxEnrollment(AccessRules.SECRETARIA));
        assertFalse(AccessRules.canValidateAuxEnrollment(AccessRules.ADMIN));
        assertFalse(AccessRules.scopeMatches(AccessRules.AUXILIAR,"PUNO","JULIACA"));
    }
}
