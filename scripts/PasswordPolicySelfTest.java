import pe.preu.javaapp.PasswordPolicy;
public class PasswordPolicySelfTest {
  public static void main(String[] args) {
    String[] valid={"123456","abcdef","ABCDEF","!!!!!!","a1!a1!","😀😀😀😀😀😀","a".repeat(128)};
    String[] invalid={"12345","abcde","!!!!!","","      ","😀😀😀😀😀","a".repeat(129)};
    for (String v:valid) if(!PasswordPolicy.isValid(v)) throw new AssertionError("Rechazo inesperado: "+v);
    for (String v:invalid) if(PasswordPolicy.isValid(v)) throw new AssertionError("Aceptacion inesperada: "+v);
    if(PasswordPolicy.isValid(null)) throw new AssertionError("null aceptado");
    System.out.println("OK: 15 comprobaciones de contrasenas flexibles");
  }
}
