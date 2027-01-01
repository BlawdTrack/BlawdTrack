package com.blawdgourmet.blawdtrack.packages.dto;

import java.time.LocalDate;

import com.blawdgourmet.blawdtrack.packages.model.PackageStatus;

/**
 * Filtros opcionales para el listado resumido de paquetes por mensajero (HU-020).
 * Un valor {@code null} significa que ese filtro no se aplica.
 *
 * @param courierId id del perfil de mensajero (tabla {@code mensajeros})
 * @param status estado del paquete
 * @param startDate fecha de inicio inclusiva del último cambio de estado
 * @param endDate fecha de fin inclusiva del último cambio de estado
 */
public record PackageWorkloadFilter(
        Long courierId,
        PackageStatus status,
        LocalDate startDate,
        LocalDate endDate) {
}
