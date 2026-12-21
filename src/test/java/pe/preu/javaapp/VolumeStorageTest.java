package pe.preu.javaapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.io.IOException;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class VolumeStorageTest {
    @TempDir Path temp;

    private Path existing(Path data) throws Exception {
        Files.createDirectories(data);
        var db=new JdbcTemplate(new DriverManagerDataSource("jdbc:sqlite:"+data.resolve("preu.sqlite3")));
        new DatabaseInitializer(db).initialize();
        Files.write(data.resolve("qr-signing.key"),new byte[32]);
        return data;
    }

    @Test void firstStartAndRestart() throws Exception {
        var mount=temp.toRealPath();
        var data=mount.resolve("datos");
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,data,false));
        VolumeStorage.validate(mount,data,true);
        existing(data);
        VolumeStorage.validate(mount,data,false);
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,mount.resolve("otra"),true));
        Files.delete(data.resolve("preu.sqlite3"));
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,data,true));
    }

    @Test void rejectsUnrelatedDirectoryAndBrokenKey() throws Exception {
        var mount=temp.toRealPath();
        var data=existing(mount.resolve("datos"));
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,mount.resolveSibling("datos"),true));
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,mount.resolve("otra"),true));
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,mount.resolve("a/../datos"),false));
        Files.delete(data.resolve("qr-signing.key"));
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,data,false));
        assertFalse(Files.exists(mount.resolve(VolumeStorage.MARKER)));
    }

    @Test void legacyLayoutAndSpaceReserve() throws Exception {
        var mount=existing(temp.toRealPath());
        VolumeStorage.validate(mount,mount,false);
        assertThrows(FileSystemException.class,()->DataMaintenance.requireSpace(mount,32L*1024*1024));
        DataMaintenance.requireSpace(mount,1024L*1024*1024);
    }

    @Test void rejectFakeMountAndLinks() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isRegularFile(Path.of("/proc/self/mountinfo")));
        var mount=temp.toRealPath();
        assertThrows(IOException.class,()->VolumeStorage.requireMount(mount));
        var link=Files.createSymbolicLink(mount.resolve("link"),mount.getParent());
        assertThrows(IOException.class,()->VolumeStorage.validate(mount,link.resolve("datos"),true));
    }

    @Test void verifiedDailyBackupAndTamperDetection() throws Exception {
        var mount=temp.toRealPath();
        var data=existing(mount.resolve("datos"));
        Files.writeString(data.resolve("material.pdf"),"material de prueba");
        var day=DataMaintenance.todayInLima();
        DataMaintenance.automaticBackup(data,day);
        Path copy=mount.resolve("respaldos/automaticos/SIGE-AUTO-"+day);
        DataMaintenance.check(copy);
        Files.writeString(copy.resolve("material.pdf"),"modificado");
        assertThrows(IOException.class,()->DataMaintenance.automaticBackup(data,day));
        assertEquals("material de prueba",Files.readString(data.resolve("material.pdf")));
    }
}
