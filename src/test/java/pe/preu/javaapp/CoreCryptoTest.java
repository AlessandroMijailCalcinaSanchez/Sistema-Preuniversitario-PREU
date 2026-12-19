package pe.preu.javaapp;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoreCryptoTest {
  @Test void hashesLegacyCompatible(){String h=CoreCrypto.hashPassword("clave de prueba 123");assertTrue(CoreCrypto.verify("clave de prueba 123",h));assertFalse(CoreCrypto.verify("incorrecta",h));}
  @Test void noPlaintextOrMalformedAccepted(){assertFalse(CoreCrypto.verify("x","x"));assertFalse(CoreCrypto.verify("x","pbkdf2_sha256$0$x$x"));}
  @Test void rolesHaveExactlyFortySevenMenus(){assertEquals(47,AccessRules.MENUS.values().stream().mapToInt(java.util.List::size).sum());}
  @Test void administrativeAttendanceIsForbidden(){assertFalse(AccessRules.canMarkAttendance(AccessRules.ADMIN));assertFalse(AccessRules.canMarkAttendance(AccessRules.ESTUDIANTE));assertTrue(AccessRules.canMarkAttendance(AccessRules.AUXILIAR));}
  @Test void secretaryValidatesAuxiliary(){assertTrue(AccessRules.canValidateAuxEnrollment(AccessRules.SECRETARIA));assertFalse(AccessRules.canValidateAuxEnrollment(AccessRules.ADMIN));}
  @Test void sitesAreScoped(){assertTrue(AccessRules.scopeMatches(AccessRules.ADMIN,"PUNO","JULIACA"));assertFalse(AccessRules.scopeMatches(AccessRules.AUXILIAR,"PUNO","JULIACA"));}
}
