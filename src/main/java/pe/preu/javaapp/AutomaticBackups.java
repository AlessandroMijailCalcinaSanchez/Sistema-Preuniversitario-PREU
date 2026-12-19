package pe.preu.javaapp;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
final class AutomaticBackups {
    private final boolean enabled;
    private ScheduledExecutorService worker;
    private LocalDate completedDay;

    AutomaticBackups(@Value("${sige.backup.automatic:true}") boolean enabled) {
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        if (!enabled) return;
        worker = Executors.newSingleThreadScheduledExecutor(task -> {
            var thread = new Thread(task, "sige-backup");
            thread.setDaemon(true);
            return thread;
        });
        worker.scheduleWithFixedDelay(this::backupToday, 0, 1, TimeUnit.HOURS);
    }

    private void backupToday() {
        LocalDate day = DataMaintenance.todayInLima();
        if (day.equals(completedDay)) return;
        try {
            DataMaintenance.automaticBackup(DataFolderLock.directory(), day);
            completedDay = day;
        } catch (Exception error) {
            System.getLogger(AutomaticBackups.class.getName()).log(System.Logger.Level.WARNING,
                    "No se completó el respaldo automático de " + day + ". Se reintentará en una hora.", error);
        }
    }

    @PreDestroy
    void stop() {
        if (worker != null) worker.shutdownNow();
    }
}
