import pe.preu.javaapp.CoreCrypto;
import pe.preu.javaapp.AccessRules;
import java.util.*;

/** Prueba autónoma: solo necesita javac/java 21 y no necesita Maven ni Python. */
public class CoreContractSelfTest {
  static int count=0;
  static void ck(boolean value,String message){count++;if(!value)throw new AssertionError(message);}
  public static void main(String[] args){
    String h=CoreCrypto.hashPassword("Prueba de migración 2026");
    ck(h.startsWith("pbkdf2_sha256$310000$"),"hash moderno");
    ck(CoreCrypto.verify("Prueba de migración 2026",h),"verifica hash");
    ck(CoreCrypto.verify("clave-de-prueba-compatibilidad","pbkdf2_sha256$310000$MDEyMzQ1Njc4OWFiY2RlZg==$nom+cojUNj1wiAb7ByeLCvqffS1sPwjMsVU7SOGYlt0="),"compatibilidad con hash Python PBKDF2 conocido");
    ck(!CoreCrypto.verify("otro",h),"rechaza clave incorrecta");
    ck(!CoreCrypto.verify("x","texto claro"),"nunca texto claro");
    ck(CoreCrypto.sha256("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"),"sha256");
    ck(CoreCrypto.token(40).length()>40,"token seguro");
    ck(AccessRules.MENUS.size()==5,"cinco roles");
    ck(AccessRules.MENUS.values().stream().mapToInt(List::size).sum()==65,"65 menús");
    ck(AccessRules.MENUS.get(AccessRules.ADMIN).size()==21,"ADMIN · cantidad");
    ck(AccessRules.MENUS.get(AccessRules.SECRETARIA).size()==21,"SECRETARIA · cantidad");
    ck(AccessRules.MENUS.get(AccessRules.AUXILIAR).size()==6,"AUXILIAR · cantidad");
    ck(AccessRules.MENUS.get(AccessRules.DOCENTE).size()==7,"DOCENTE · cantidad");
    ck(AccessRules.MENUS.get(AccessRules.ESTUDIANTE).size()==10,"ESTUDIANTE · cantidad");
    ck(!AccessRules.canMarkAttendance(AccessRules.ADMIN),"admin no marca");
    ck(AccessRules.canMarkAttendance(AccessRules.AUXILIAR),"aux marca");
    ck(AccessRules.canMarkAttendance(AccessRules.SECRETARIA),"secret marca");
    ck(!AccessRules.canMarkAttendance(AccessRules.DOCENTE),"docente no marca");
    ck(AccessRules.canValidateAuxEnrollment(AccessRules.SECRETARIA),"secret valida");
    ck(!AccessRules.canValidateAuxEnrollment(AccessRules.ADMIN),"admin no valida aux");
    ck(!AccessRules.scopeMatches(AccessRules.AUXILIAR,"PUNO","JULIACA"),"sin otra sede");
    ck(AccessRules.scopeMatches(AccessRules.ADMIN,"PUNO","JULIACA"),"admin ambas sedes");
    ck(!AccessRules.canRead(AccessRules.AUXILIAR,"payments"),"aux sin pagos privados");
    ck(!AccessRules.canRead(AccessRules.DOCENTE,"students"),"docente sin padron");
    System.out.println("OK: "+count+" comprobaciones sin Python.");
  }
}
