package pe.preu.javaapp;

/**
 * Politica de contrasenas elegidas manualmente por el usuario.
 * Se cuenta por caracteres Unicode, no unidades UTF-16.
 * No se exige mezclar letras, digitos o simbolos.
 * Las contrasenas generadas automaticamente siguen siendo aleatorias y largas.
 */
public final class PasswordPolicy {
    public static final int MIN_LENGTH = 6;
    public static final int MAX_LENGTH = 128;
    private PasswordPolicy() { }

    public static boolean isValid(String password) {
        if (password == null || password.isBlank()) return false;
        int count = password.codePointCount(0, password.length());
        return count >= MIN_LENGTH && count <= MAX_LENGTH;
    }
}
