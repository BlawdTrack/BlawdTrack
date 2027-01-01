package com.blawdgourmet.blawdtrack.packages.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;

import com.blawdgourmet.blawdtrack.packages.dto.HistoricalPackageReportEntry;
import com.blawdgourmet.blawdtrack.users.constant.RoleName;

/** Generación de reportes sobre el historial conservado de paquetes (HU-020 T02). */
public interface HistoricalPackageReportService {

    @PreAuthorize("hasAnyRole('" + RoleName.SALES_ADMIN + "', '" + RoleName.SUPER_USER + "')")
    List<HistoricalPackageReportEntry> between(LocalDate startDate, LocalDate endDate);
}
