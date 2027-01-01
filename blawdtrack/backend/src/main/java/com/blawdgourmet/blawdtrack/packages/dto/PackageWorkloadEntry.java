package com.blawdgourmet.blawdtrack.packages.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.blawdgourmet.blawdtrack.packages.model.PackageStatus;

/**
 * Fila del listado resumido de la carga de trabajo de los mensajeros (HU-020).
 *
 * @param shipmentNumber número de envío
 * @param customerName nombre del cliente
 * @param assignedCourier nombre completo del mensajero asignado, o {@code null} si no tiene
 * @param status estado actual del paquete
 * @param totalCost suma de cantidad × precio unitario de los artículos registrados
 * @param lastStatusChangeAt fecha y hora del último evento de cambio de estado, o {@code null} si no hay historial
 */
public record PackageWorkloadEntry(
        String shipmentNumber,
        String customerName,
        String assignedCourier,
        PackageStatus status,
        BigDecimal totalCost,
        LocalDateTime lastStatusChangeAt) {
}
