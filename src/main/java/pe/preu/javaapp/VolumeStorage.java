package pe.preu.javaapp;

import java.io.IOException;
import java.nio.file.*;
import java.util.Set;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Validación anterior a Spring, a la creación de SQLite y a la generación de la clave QR. */
final class VolumeStorage {
    static final String MARKER = ".sige-datos-v1";
    static final String LEGACY_BACKUPS = ".sige-respaldos";
    private static final String DB = "preu.sqlite3";
    private static final String KEY = "qr-signing.key";
    private static Path volume;

    private VolumeStorage() {}

    static boolean railway() {
        return !System.getenv().getOrDefault("RAILWAY_SERVICE_ID","").isBlank();
    }

    static void prepare() throws IOException {
        if (!railway()) return;
        String raw = System.getenv().getOrDefault("RAILWAY_VOLUME_MOUNT_PATH","");
        if (raw.isBlank()) throw new IOException("Falta el volumen de Railway. No se iniciará con almacenamiento temporal.");
        Path mount = Path.of(raw).normalize();
        requireMount(mount);
        Path data = Path.of(System.getenv().getOrDefault("PREU_DATA_DIR",""));
        validate(mount, data, "1".equals(System.getenv("PREU_INIT_VOLUME")));
        volume = mount;
    }

    static void requireMount(Path mount) throws IOException {
        if (!mount.isAbsolute() || mount.getParent()==null || !mount.toRealPath().equals(mount)
                || !Files.isDirectory(mount) || !Files.isWritable(mount))
            throw new IOException("El volumen debe ser un directorio real con permiso de escritura.");
        // La variable por sí sola no prueba que el volumen esté conectado en este contenedor.
        String encoded = mount.toString().replace("\\","\\134").replace(" ","\\040");
        try (var lines = Files.lines(Path.of("/proc/self/mountinfo"))) {
            if (lines.map(s -> s.split(" ",6)).noneMatch(p -> p.length >= 5 && p[4].equals(encoded)))
                throw new IOException("Railway indicó una ruta sin un volumen montado. Revisa el montaje.");
        }
    }

    static void validate(Path mount, Path data, boolean initialize) throws IOException {
        if (!data.isAbsolute() || !data.normalize().equals(data) || !data.startsWith(mount))
            throw new IOException("PREU_DATA_DIR debe estar dentro del volumen de Railway.");
        for (Path p=data; !p.equals(mount); p=p.getParent()) {
            if (Files.isSymbolicLink(p) || (Files.exists(p,NOFOLLOW_LINKS) &&
                    (!Files.isDirectory(p) || !Files.getFileStore(p).equals(Files.getFileStore(mount)))))
                throw new IOException("La ruta de datos contiene un enlace o un montaje diferente.");
        }
        Path marker=mount.resolve(MARKER);
        String relative=mount.equals(data)?".":mount.relativize(data).toString();
        boolean known=Files.exists(marker,NOFOLLOW_LINKS);
        if (known && (!Files.isRegularFile(marker,NOFOLLOW_LINKS) || !Files.readString(marker).equals(relative)))
            throw new IOException("La ruta difiere de la registrada en este volumen. Recupera la ruta original.");
        for (Path dir : Set.of(mount,mount.resolve("datos"))) {
            if (!dir.equals(data) && Files.exists(dir.resolve(DB),NOFOLLOW_LINKS))
                throw new IOException("Se encontró otra base en el volumen. Revisa la ubicación original.");
        }
        Path db=data.resolve(DB), key=data.resolve(KEY);
        if (Files.exists(db,NOFOLLOW_LINKS)) {
            if (!Files.isRegularFile(db,NOFOLLOW_LINKS) || Files.size(db)<100 ||
                    !Files.isRegularFile(key,NOFOLLOW_LINKS) || Files.size(key)!=32)
                throw new IOException("Base o clave QR incompleta. Restaura ambas desde una copia verificada.");
            // Rechazar bases vacías o ajenas antes de que el inicializador cree las tablas.
            try (var conn=java.sql.DriverManager.getConnection("jdbc:sqlite:"+db.toUri()+"?mode=ro");
                 var stmt=conn.createStatement();
                 var rows=stmt.executeQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('users','students','enrollments','payments','attendance')")) {
                if (!rows.next() || rows.getInt(1)!=5) throw new IOException("Faltan tablas de SIGE PreU en el volumen.");
            } catch (java.sql.SQLException e) {throw new IOException("No se pudo abrir la base original para lectura.",e);}
        } else {
            if (known || !initialize || Files.exists(key,NOFOLLOW_LINKS))
                throw new IOException("Falta la base original. Usa PREU_INIT_VOLUME=1 solo para el primer arranque de un volumen vacío.");
            try (var files=Files.list(mount)) {
                if (files.anyMatch(f->!f.getFileName().toString().equals("lost+found") && !f.equals(data)))
                    throw new IOException("El volumen no está vacío. Revisa los archivos antes de inicializar.");
            }
            if (!data.equals(mount) && Files.exists(data)) try(var files=Files.list(data)) {
                if (files.findAny().isPresent()) throw new IOException("Hay archivos sin base de datos. Revisa el respaldo.");
            }
        }
        if (!known) Files.writeString(marker,relative,StandardOpenOption.CREATE_NEW);
    }

    static Path lockFile(Path data) {
        return data.equals(volume)?data.resolve(".sige.lock"):data.resolveSibling("." + data.getFileName() + ".sige.lock");
    }

    static Path backups(Path data) throws IOException {
        Path root=data.equals(volume)?data.resolve(LEGACY_BACKUPS):data.resolveSibling("respaldos");
        if (root.equals(data) || Files.isSymbolicLink(root) || Files.isSymbolicLink(root.resolve("automaticos")))
            throw new IOException("Carpeta de respaldos no válida.");
        return root;
    }

    static boolean mounted(Path data) throws IOException {
        if (volume==null) return false;
        requireMount(volume);
        return data.toRealPath().startsWith(volume) && Files.isRegularFile(volume.resolve(MARKER),NOFOLLOW_LINKS)
                && Files.getFileStore(data).equals(Files.getFileStore(volume));
    }
}
