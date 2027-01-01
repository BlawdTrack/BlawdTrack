package com.blawdgourmet.blawdtrack.packages.retention;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Política de retención del historial de paquetes (HU-020 T02): los datos de paquetes y sus eventos
 * de auditoría deben permanecer disponibles para consulta y reportes durante al menos 6 meses.
 * El sistema no ejecuta borrados por antigüedad sobre paquetes ni auditorías.
 */
public final class PackageHistoryRetentionPolicy {

    public static final int MINIMUM_RETENTION_MONTHS = 6;

    private PackageHistoryRetentionPolicy() {
    }

    /** Fecha más antigua cuyo historial de paquetes debe seguir siendo recuperable. */
    public static LocalDate earliestGuaranteedDate(LocalDate referenceDate) {
        return referenceDate.minusMonths(MINIMUM_RETENTION_MONTHS);
    }

    /** Indica si un evento se encuentra dentro de la ventana mínima de retención garantizada. */
    public static boolean isWithinGuaranteedRetention(LocalDateTime eventAt, LocalDate referenceDate) {
        LocalDateTime floor = earliestGuaranteedDate(referenceDate).atStartOfDay();
        return !eventAt.isBefore(floor);
    }
}
