package pe.preu.javaapp;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Compatibilidad de hashes PBKDF2 y tokens con SIGE PreU/FastAPI. Sin almacenamiento de contrasenas claras. */
public final class CoreCrypto {
    private static final SecureRandom RNG = new SecureRandom();
    private CoreCrypto() {}
    public static boolean verify(String password, String stored) {
        try {
            String[] p = stored.split("\\$", -1);
            if (p.length != 4 || !p[0].equals("pbkdf2_sha256")) return false;
            int rounds = Integer.parseInt(p[1]);
            if (rounds < 10_000 || rounds > 2_000_000) return false;
            byte[] salt = Base64.getDecoder().decode(p[2]);
            byte[] digest = Base64.getDecoder().decode(p[3]);
            if (digest.length < 16 || digest.length > 64) return false;
            byte[] actual = pbkdf2(password, salt, rounds, digest.length);
            return MessageDigest.isEqual(actual, digest);
        } catch (Exception ex) { return false; }
    }
    public static String hashPassword(String password) {
        if (password == null || password.isEmpty()) throw new IllegalArgumentException("Clave vacia");
        byte[] salt = new byte[16]; RNG.nextBytes(salt);
        return "pbkdf2_sha256$310000$" + Base64.getEncoder().encodeToString(salt) + "$"
            + Base64.getEncoder().encodeToString(pbkdf2(password, salt, 310000, 32));
    }
    static byte[] pbkdf2(String value, byte[] salt, int rounds, int outputBytes) {
        try {
            PBEKeySpec s = new PBEKeySpec(value.toCharArray(), salt, rounds, outputBytes * 8);
            try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(s).getEncoded(); }
            finally { s.clearPassword(); }
        } catch (Exception ex) { throw new IllegalStateException("PBKDF2 no disponible", ex); }
    }
    public static String token(int bytes) { byte[] v = new byte[bytes]; RNG.nextBytes(v); return Base64.getUrlEncoder().withoutPadding().encodeToString(v); }
    public static String sha256(String v) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
