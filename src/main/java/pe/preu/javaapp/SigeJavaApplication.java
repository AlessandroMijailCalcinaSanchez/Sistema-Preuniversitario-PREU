package pe.preu.javaapp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SigeJavaApplication {
    private static DataFolderLock runningLock;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "maintenance".equals(args[0])) {
            try {
                DataMaintenance.run(args);
            } catch (Exception error) {
                System.err.println("Mantenimiento: " + error.getMessage());
                System.exit(1);
            }
            return;
        }
        // El bloqueo pertenece al proceso y se libera cuando termina la JVM.
        VolumeStorage.prepare();
        var data = DataFolderLock.directory();
        runningLock = DataFolderLock.acquire(data);
        try {
            DataMaintenance.requireReady(data);
            SpringApplication.run(SigeJavaApplication.class, args);
        } catch (Exception | Error error) {
            try {
                runningLock.close();
            } catch (Exception closeFailure) {
                error.addSuppressed(closeFailure);
            }
            throw error;
        }
    }
}
