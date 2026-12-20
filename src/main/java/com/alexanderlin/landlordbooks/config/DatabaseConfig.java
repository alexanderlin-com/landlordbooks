package com.alexanderlin.landlordbooks.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.sqlite.SQLiteConfig;

@Configuration
public class DatabaseConfig {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConfig.class);

    @Bean
    public DataSource dataSource(AppProperties props) throws IOException {
        Path dir = props.dataDir() == null || props.dataDir().isBlank()
                ? AppDataPaths.defaultDataDir()
                : Path.of(props.dataDir());
        Files.createDirectories(dir);
        Path db = dir.resolve(props.dbFile()).toAbsolutePath();
        log.info("Database file: {}", db);

        // SQLite settings are per connection, so they go on every connection the pool opens.
        SQLiteConfig sqlite = new SQLiteConfig();
        sqlite.enforceForeignKeys(true); // off by default in SQLite
        sqlite.setJournalMode(SQLiteConfig.JournalMode.WAL);
        sqlite.setBusyTimeout(5_000);

        HikariConfig pool = new HikariConfig();
        pool.setPoolName("landlordbooks");
        pool.setJdbcUrl("jdbc:sqlite:" + db);
        pool.setDataSourceProperties(sqlite.toProperties());
        pool.setMaximumPoolSize(4); // SQLite has one writer; a small pool is enough
        return new HikariDataSource(pool);
    }
}
