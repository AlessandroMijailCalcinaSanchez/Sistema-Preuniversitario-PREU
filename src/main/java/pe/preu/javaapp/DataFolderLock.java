package pe.preu.javaapp;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

final class DataFolderLock implements AutoCloseable {
    private final FileChannel channel;
    private final FileLock lock;

    private DataFolderLock(FileChannel channel, FileLock lock) {
        this.channel = channel;
        this.lock = lock;
    }

    static Path directory() throws IOException {
        String configured = System.getenv("PREU_DATA_DIR");
        Path path = Path.of(configured == null || configured.isBlank() ? "datos" : configured)
                .toAbsolutePath().normalize();
        if (path.getParent() == null || Files.isSymbolicLink(path)) {
            throw new IOException("Selecciona una carpeta de datos local sin enlaces simbólicos.");
        }
        Files.createDirectories(path.getParent());
        return path.getParent().toRealPath().resolve(path.getFileName());
    }

    static DataFolderLock acquire(Path data) throws IOException {
        Path marker = data.resolveSibling("." + data.getFileName() + ".sige.lock");
        FileChannel channel = FileChannel.open(marker, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            FileLock lock = channel.tryLock();
            if (lock != null) return new DataFolderLock(channel, lock);
        } catch (OverlappingFileLockException ignored) {
            // Otra operación de mantenimiento tiene el bloqueo en este mismo proceso.
        } catch (IOException | RuntimeException error) {
            channel.close();
            throw error;
        }
        channel.close();
        throw new IOException("La carpeta de datos está en uso. Cierra SIGE PreU y termina otras operaciones de mantenimiento.");
    }

    @Override public void close() throws IOException {
        try (channel) {
            lock.close();
        }
    }
}
