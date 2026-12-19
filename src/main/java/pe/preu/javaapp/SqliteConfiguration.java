package pe.preu.javaapp;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import javax.sql.DataSource;
import java.nio.file.*;

@Configuration
public class SqliteConfiguration {
    @Bean
    public DataSource institutionalDatabase() {
        String root = System.getenv("PREU_DATA_DIR");
        // Por defecto, crea una carpeta local nueva; no se requiere una base anterior.
        if (root == null || root.isBlank()) root = "datos";
        Path dir = Path.of(root).toAbsolutePath().normalize();
        try { Files.createDirectories(dir); } catch (Exception ex) { throw new IllegalStateException("No se puede crear la carpeta de datos: " + dir,ex); }
        Path db = dir.resolve("preu.sqlite3");
        // Si existe, se conserva. Si no existe, SQLite creará una base sin usuarios.
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.sqlite.JDBC");
        ds.setUrl("jdbc:sqlite:"+db);
        java.util.Properties sqlProperties = new java.util.Properties();
        sqlProperties.setProperty("foreign_keys", "true");
        sqlProperties.setProperty("busy_timeout", "5000");
        ds.setConnectionProperties(sqlProperties);
        return ds;
    }
    @Bean public JdbcTemplate jdbc(DataSource ds) { return new JdbcTemplate(ds); }
}
