package pe.preu.javaapp;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

final class DataMaintenance {
    private static final String DATABASE = "preu.sqlite3";
    private static final String QR_KEY = "qr-signing.key";
    private static final String MANIFEST = "SIGE-SHA256.txt";
    private static final String AUTOMATIC_PREFIX = "SIGE-AUTO-";
    private static final java.util.regex.Pattern AUTOMATIC_NAME = java.util.regex.Pattern.compile(
            "^SIGE-AUTO-([0-9]{4}-[0-9]{2}-[0-9]{2})$");
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private DataMaintenance() {}

    static void run(String[] arguments) throws IOException, SQLException {
        if (arguments.length != 3) {
            throw new IOException("Indica una operación de mantenimiento y la ruta del respaldo.");
        }
        Path data = DataFolderLock.directory();
        Path requested = Path.of(arguments[2]).toAbsolutePath().normalize();
        try (var ignored = DataFolderLock.acquire(data)) {
            switch (arguments[1]) {
                case "backup" -> {
                    requireReady(data);
                    backup(data, requested);
                }
                case "verify" -> verify(requested.toRealPath());
                case "restore" -> {
                    requireReady(data);
                    restore(data, requested.toRealPath());
                }
                default -> throw new IOException("Operación de mantenimiento desconocida.");
            }
        }
    }

    private static void backup(Path data, Path backupRoot) throws IOException, SQLException {
        validateFiles(data);
        if (backupRoot.startsWith(data)) throw new IOException("Guarda el respaldo fuera de la carpeta de datos.");
        Files.createDirectories(backupRoot);
        backupRoot = backupRoot.toRealPath();
        if (backupRoot.startsWith(data)) throw new IOException("Guarda el respaldo fuera de la carpeta de datos.");
        Path destination = backupRoot.resolve("SIGE-PreU-" + suffix());
        Path staging = Files.createTempDirectory(backupRoot,".sige-respaldo-");
        try {
            copy(data, staging, true, false);
            checkpoint(staging);
            Files.write(staging.resolve(MANIFEST), signatures(staging));
            check(staging);
            Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE);
            System.out.println("Respaldo verificado: " + destination);
        } finally {
            removeStaging(staging);
        }
    }

    static synchronized void automaticBackup(Path data, LocalDate day) throws IOException, SQLException {
        requireReady(data);
        validateFiles(data);
        Path parent = VolumeStorage.backups(data).resolve("automaticos");

        Files.createDirectories(parent);
        Path root = parent.toRealPath();
        if (!root.equals(parent)) throw new IOException("Ruta de respaldo no válida.");
        Path destination = root.resolve(AUTOMATIC_PREFIX + day);
        if (Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.isDirectory(destination,LinkOption.NOFOLLOW_LINKS)) throw new IOException("Copia automática inválida.");
            check(destination);
            return;
        }

        snapshot(data,root,destination);
        expireAutomaticBackups(root, day.minusDays(90));
    }

    static synchronized String manualSnapshot() throws IOException, SQLException {
        Path data=DataFolderLock.directory().toRealPath();
        requireReady(data);
        validateFiles(data);
        Path parent=VolumeStorage.backups(data);
        Files.createDirectories(parent);
        Path root=parent.toRealPath();
        if(!root.equals(parent))throw new IOException("Carpeta de copias inválida.");
        Path destination=root.resolve("SIGE-PreU-"+suffix());
        snapshot(data,root,destination);
        return destination.getFileName().toString();
    }

    // Estimación conservadora. No eliminar copias anteriores para hacer sitio.
    static void requireSpace(Path data,long free) throws IOException {
        final long reserve=32L*1024*1024;
        long[] needed={reserve};
        Files.walkFileTree(data,new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path dir,BasicFileAttributes attrs) {
                return dir.equals(data.resolve(VolumeStorage.LEGACY_BACKUPS))?
                    FileVisitResult.SKIP_SUBTREE:FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file,BasicFileAttributes attrs) throws IOException {
                needed[0]+=attrs.size()+4096;
                if (needed[0]>free) throw new java.nio.file.FileSystemException(null,null,
                        "No hay espacio para el respaldo y la reserva de 32 MiB.");
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void snapshot(Path data,Path root,Path destination) throws IOException, SQLException {
        requireSpace(data,Files.getFileStore(root).getUsableSpace());
        Path staging = Files.createTempDirectory(root, ".sige-automatico-");
        try {
            var properties = new java.util.Properties();
            properties.setProperty("busy_timeout", "5000");
            try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve(DATABASE), properties)) {
                try (var snapshot = connection.prepareStatement("VACUUM INTO ?")) {
                    snapshot.setString(1, staging.resolve(DATABASE).toString());
                    snapshot.execute();
                }
            }
            // Las cargas guardan archivos identificados por UUID antes de confirmar
            // su referencia en SQLite. Las revisiones conservan las versiones previas.
            copy(data, staging, true, true);
            Files.write(staging.resolve(MANIFEST), signatures(staging));
            check(staging);
            Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE);
            System.out.println("Respaldo verificado: " + destination);
        } finally {
            removeStaging(staging);
        }
    }

    private static void expireAutomaticBackups(Path root, LocalDate cutoff) throws IOException {
        try (var entries = Files.list(root)) {
            for (Path path : entries.toList()) {
                var match = AUTOMATIC_NAME.matcher(path.getFileName().toString());
                if (!match.matches() || !Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) continue;
                try {
                    LocalDate date = LocalDate.parse(match.group(1));
                    if (date.isAfter(cutoff)) continue;
                    check(path);
                    Path expired = root.resolve(".sige-vencido-" + UUID.randomUUID());
                    Files.move(path, expired, StandardCopyOption.ATOMIC_MOVE);
                    removeStaging(expired);
                } catch (IOException | SQLException | java.time.format.DateTimeParseException error) {
                    System.getLogger(DataMaintenance.class.getName()).log(System.Logger.Level.WARNING,
                            "No se pudo retirar una copia automática vencida: " + path, error);
                }
            }
        }
    }

    static LocalDate todayInLima() {
        return LocalDate.now(LIMA);
    }

    private static void verify(Path backup) throws IOException, SQLException {
        check(backup);
        System.out.println("Respaldo íntegro: " + backup);
    }

    private static void restore(Path data, Path backup) throws IOException, SQLException {
        if (backup.startsWith(data) || data.startsWith(backup)) {
            throw new IOException("El respaldo y la carpeta de datos deben estar separados.");
        }
        check(backup);
        Path staging = Files.createTempDirectory(data.getParent(), ".sige-restauracion-");
        Path previous = data.resolveSibling(data.getFileName() + "-anterior-" + suffix());
        try {
            copy(backup, staging, false, false);
            check(staging);
            Files.delete(staging.resolve(MANIFEST));
            boolean hasPrevious = Files.exists(data, LinkOption.NOFOLLOW_LINKS);
            Path marker = restoreMarker(data);
            Files.writeString(marker, "Datos: " + data + System.lineSeparator()
                    + "Datos anteriores: " + previous + System.lineSeparator()
                    + "Respaldo elegido: " + backup + System.lineSeparator(),
                    java.nio.file.StandardOpenOption.CREATE_NEW);
            boolean previousMoved = false;
            try {
                if (hasPrevious) {
                    Files.move(data, previous, StandardCopyOption.ATOMIC_MOVE);
                    previousMoved = true;
                }
                Files.move(staging, data, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException failure) {
                if (previousMoved) {
                    try {
                        Files.move(previous, data, StandardCopyOption.ATOMIC_MOVE);
                    } catch (IOException rollback) {
                        failure.addSuppressed(rollback);
                        throw new IOException("La carpeta anterior se conserva en " + previous, failure);
                    }
                }
                Files.delete(marker);
                throw failure;
            }
            Files.delete(marker);
            System.out.println("Datos restaurados: " + data);
            if (hasPrevious) System.out.println("Datos anteriores conservados en: " + previous);
        } finally {
            removeStaging(staging);
        }
    }

    static void requireReady(Path data) throws IOException {
        Path marker = restoreMarker(data);
        if (Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Hay una restauración interrumpida. Consulta el archivo " + marker + " y la guía de recuperación.");
        }
    }

    private static Path restoreMarker(Path data) {
        return data.resolveSibling("." + data.getFileName() + ".sige-restauracion.txt");
    }

    private static String suffix() {
        return LocalDateTime.now(LIMA).format(STAMP) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    static void check(Path directory) throws IOException, SQLException {
        validateFiles(directory);
        Path manifest = directory.resolve(MANIFEST);
        if (!Files.isRegularFile(manifest, LinkOption.NOFOLLOW_LINKS)
                || !Files.readAllLines(manifest).equals(signatures(directory))) {
            throw new IOException("La lista de archivos o sus sumas SHA-256 no coinciden con el respaldo.");
        }
        if (Files.exists(directory.resolve(DATABASE + "-wal")) || Files.exists(directory.resolve(DATABASE + "-shm"))) {
            throw new IOException("El respaldo contiene archivos temporales pendientes de SQLite.");
        }
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + directory.resolve(DATABASE).toUri() + "?mode=ro&immutable=1");
             var query = connection.createStatement()) {
            try (var result = query.executeQuery("PRAGMA quick_check")) {
                if (!result.next() || !"ok".equals(result.getString(1))) {
                    throw new IOException("SQLite detectó daños en la base del respaldo.");
                }
            }
            try (var result = query.executeQuery("""
                    SELECT COUNT(*) FROM sqlite_master WHERE type='table'
                    AND name IN ('users','students','enrollments','payments','attendance')
                    """)) {
                if (!result.next() || result.getInt(1) != 5) {
                    throw new IOException("La base no contiene las tablas principales de SIGE PreU.");
                }
            }
        }
    }

    private static void checkpoint(Path directory) throws IOException, SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + directory.resolve(DATABASE));
             var query = connection.createStatement();
             var result = query.executeQuery("PRAGMA journal_mode=DELETE")) {
            if (!result.next() || !"delete".equalsIgnoreCase(result.getString(1))) {
                throw new IOException("No fue posible consolidar las operaciones pendientes de SQLite.");
            }
        }
    }

    private static void validateFiles(Path directory) throws IOException {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(directory.resolve(DATABASE), LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("No se encontró la base preu.sqlite3.");
        }
        Path key = directory.resolve(QR_KEY);
        if (!Files.isRegularFile(key, LinkOption.NOFOLLOW_LINKS) || Files.size(key) != 32) {
            throw new IOException("Falta la clave QR de 32 bytes o está dañada.");
        }
    }

    private static void copy(Path source, Path target, boolean dataFolder, boolean databaseAlreadyCopied) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path dir,BasicFileAttributes attrs) throws IOException {
                if (dataFolder && dir.equals(source.resolve(VolumeStorage.LEGACY_BACKUPS))) return FileVisitResult.SKIP_SUBTREE;
                if (!dir.equals(source)) Files.createDirectory(target.resolve(source.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFile(Path file,BasicFileAttributes attrs) throws IOException {
                Path relative = source.relativize(file);
                String name = relative.toString();
                if (!attrs.isRegularFile()) throw new IOException("El respaldo admite únicamente archivos regulares: " + relative);
                if (dataFolder && (name.equals(".sige.lock") || name.equals(VolumeStorage.MARKER) || name.equals(DATABASE + "-shm") || name.equals(MANIFEST))) return FileVisitResult.CONTINUE;
                if (databaseAlreadyCopied && (name.equals(DATABASE) || name.equals(DATABASE + "-wal")
                        || name.equals(DATABASE + "-journal"))) return FileVisitResult.CONTINUE;
                Files.copy(file, target.resolve(relative));
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static List<String> signatures(Path directory) throws IOException {
        List<String> lines = new ArrayList<>();
        try (var entries = Files.walk(directory)) {
            for (Path file : entries.sorted(Comparator.comparing(path -> portable(directory.relativize(path)))).toList()) {
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) continue;
                if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Archivo no regular: " + file);
                String name = portable(directory.relativize(file));
                if (name.equals(MANIFEST)) continue;
                if (name.contains("\n") || name.contains("\r")) throw new IOException("Nombre de archivo no admitido.");
                var digest = sha256();
                try (var stream = new java.security.DigestInputStream(Files.newInputStream(file), digest)) {
                    stream.transferTo(java.io.OutputStream.nullOutputStream());
                }
                lines.add(HexFormat.of().formatHex(digest.digest()) + "  " + name);
            }
        }
        return lines;
    }

    private static String portable(Path path) {
        return path.toString().replace(path.getFileSystem().getSeparator(), "/");
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    private static void removeStaging(Path staging) throws IOException {
        if (!Files.exists(staging)) return;
        try (var paths = Files.walk(staging)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }
}
