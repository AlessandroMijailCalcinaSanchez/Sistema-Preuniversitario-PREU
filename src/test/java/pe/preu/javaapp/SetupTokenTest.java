package pe.preu.javaapp;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SetupTokenTest {
 @Test void requiresExactStrongToken(){
  String key="a".repeat(64);
  assertTrue(FirstSetupController.matchesToken(key,key));
  assertFalse(FirstSetupController.matchesToken(key,"b".repeat(64)));
  assertFalse(FirstSetupController.matchesToken("short","short"));
  assertFalse(FirstSetupController.matchesToken(null,key));
  assertFalse(FirstSetupController.matchesToken(key,null));
 }
}
