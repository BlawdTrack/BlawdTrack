package com.blawdgourmet.blawdtrack.packages;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.blawdgourmet.blawdtrack.packages.retention.PackageHistoryRetentionPolicy;

/** HU-020 T02: la política garantiza al menos 6 meses de conservación del historial. */
class PackageHistoryRetentionPolicyTest {

    @Test
    void laRetencionMinimaEsDeAlMenosSeisMeses() {
        assertThat(PackageHistoryRetentionPolicy.MINIMUM_RETENTION_MONTHS).isGreaterThanOrEqualTo(6);
    }

    @Test
    void laFechaMasAntiguaGarantizadaSeCalculaSeisMesesAtras() {
        LocalDate reference = LocalDate.of(2026, 8, 31);

        assertThat(PackageHistoryRetentionPolicy.earliestGuaranteedDate(reference))
                .isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void unEventoDeExactamenteSeisMesesSigueDentroDeLaVentanaGarantizada() {
        LocalDate reference = LocalDate.of(2026, 8, 15);
        LocalDateTime sixMonthsAgo = LocalDate.of(2026, 2, 15).atStartOfDay();

        assertThat(PackageHistoryRetentionPolicy.isWithinGuaranteedRetention(sixMonthsAgo, reference)).isTrue();
        assertThat(PackageHistoryRetentionPolicy.isWithinGuaranteedRetention(
                sixMonthsAgo.minusNanos(1), reference)).isFalse();
    }
}
