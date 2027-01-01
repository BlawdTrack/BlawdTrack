package com.blawdgourmet.blawdtrack.packages.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.blawdgourmet.blawdtrack.packages.model.PackageStatus;

/**
 * Fila del reporte histórico de paquetes (HU-020 T02). Incluye el resumen del envío y la fecha del
 * último cambio de estado registrado, tal como se conserva en la auditoría.
 */
public record HistoricalPackageReportEntry(
        String shipmentNumber,
        String customerName,
        String assignedCourier,
        PackageStatus status,
        BigDecimal totalCost,
        LocalDateTime lastStatusChangeAt) {
}
