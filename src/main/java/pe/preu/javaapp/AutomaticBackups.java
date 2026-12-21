package pe.preu.javaapp;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.event.TransactionalEventListener;
import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
final class AutomaticBackups {
    private final boolean enabled;
    private ScheduledExecutorService worker;
    private final JdbcTemplate db;
    private volatile LocalDate completedDay;
    private volatile boolean failed;
    record Installed() {}

    String state() {
        if (!enabled) return "disabled";
        if (failed) return "error";
        return DataMaintenance.todayInLima().equals(completedDay)?"verified":"pending";
    }

    void failedCheck(String name) {
        if (name.equals("SIGE-AUTO-"+DataMaintenance.todayInLima())) {
            failed = true;
            completedDay = null;
        }
    }

    @TransactionalEventListener
    void onInstalled(Installed event) {
        if (worker!=null && !worker.isShutdown()) worker.execute(this::backupToday);
    }

    AutomaticBackups(@Value("${sige.backup.automatic:true}") boolean enabled, JdbcTemplate db) {
        this.db = db;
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
            if (db.queryForList("SELECT 1 FROM users LIMIT 1").isEmpty()) return;
            DataMaintenance.automaticBackup(DataFolderLock.directory(), day);
            completedDay = day;
            failed = false;
        } catch (Exception error) {
            failed = true;
            System.getLogger(AutomaticBackups.class.getName()).log(System.Logger.Level.WARNING,
                    "No se completó el respaldo automático de " + day + ". Se reintentará en una hora.", error);
        }
    }

    @PreDestroy
    void stop() {
        if (worker != null) worker.shutdownNow();
    }
}
