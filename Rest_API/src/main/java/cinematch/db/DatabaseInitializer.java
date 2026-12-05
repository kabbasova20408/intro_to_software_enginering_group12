package cinematch.db;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;

public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize(DataSource dataSource) {

        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .validateMigrationNaming(true)
                .load()
                .migrate();
    }
}
