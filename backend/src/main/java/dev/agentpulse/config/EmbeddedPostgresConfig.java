package dev.agentpulse.config;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.nio.file.Path;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

/** Runs a real PostgreSQL binary in-process so the app works without Docker (profile "dev" / tests). */
@Configuration
@Profile({"dev", "test"})
@ConditionalOnClass(name = "io.zonky.test.db.postgres.embedded.EmbeddedPostgres")
public class EmbeddedPostgresConfig {

    @Bean(destroyMethod = "close")
    public EmbeddedPostgres embeddedPostgres(
            @Value("${agentpulse.embedded-postgres.port:0}") int port,
            @Value("${agentpulse.embedded-postgres.data-dir:}") String dataDir) throws IOException {
        EmbeddedPostgres.Builder b = EmbeddedPostgres.builder();
        if (port > 0) b.setPort(port);
        if (!dataDir.isBlank()) b.setDataDirectory(Path.of(dataDir)).setCleanDataDirectory(false);
        return b.start();
    }

    @Bean
    @Primary
    public DataSource dataSource(EmbeddedPostgres pg) {
        return pg.getPostgresDatabase();
    }
}
