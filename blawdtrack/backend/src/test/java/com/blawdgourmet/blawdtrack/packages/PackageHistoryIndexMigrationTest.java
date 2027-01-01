package com.blawdgourmet.blawdtrack.packages;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** HU-020 T02: la migración indexa fecha_hora para consultar históricos de 6 meses sin recorrer la tabla. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:retention-migration-test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate"
})
class PackageHistoryIndexMigrationTest {

    @Autowired private JdbcTemplate jdbc;

    @Test
    void migracionV25CreaElIndicePorFechaDeAuditoria() {
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM \"flyway_schema_history\" WHERE \"version\" = '25' AND \"success\" = TRUE",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.INDEX_COLUMNS "
                        + "WHERE TABLE_NAME = 'AUDITORIAS' AND COLUMN_NAME = 'FECHA_HORA' "
                        + "AND INDEX_NAME = 'IDX_AUDITORIAS_FECHA_HORA'",
                Integer.class)).isPositive();
    }
}
