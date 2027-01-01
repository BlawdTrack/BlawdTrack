package com.blawdgourmet.blawdtrack.packages.controller;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.blawdgourmet.blawdtrack.common.dto.ApiError;
import com.blawdgourmet.blawdtrack.packages.dto.HistoricalPackageReportEntry;
import com.blawdgourmet.blawdtrack.packages.exception.InvalidHistoricalReportRangeException;
import com.blawdgourmet.blawdtrack.packages.retention.PackageHistoryRetentionPolicy;
import com.blawdgourmet.blawdtrack.packages.service.HistoricalPackageReportService;
import com.blawdgourmet.blawdtrack.users.constant.RoleName;

import lombok.RequiredArgsConstructor;

/**
 * Reporte histórico de paquetes (HU-020 T02). Permite generar reportes sobre datos de hasta
 * 6 meses de antigüedad (y mayores si se solicita un rango explícito), sin paginación ni corte
 * que descarte paquetes antiguos.
 */
@RestController
@RequestMapping("/api/v1/packages")
@RequiredArgsConstructor
public class HistoricalPackageReportController {

    private static final String REPORT_ROLE =
            "hasAnyRole('" + RoleName.SALES_ADMIN + "', '" + RoleName.SUPER_USER + "')";

    private final HistoricalPackageReportService service;

    /**
     * Obtiene el reporte histórico de paquetes. Sin parámetros devuelve la ventana mínima
     * garantizada de retención (últimos 6 meses); con fechas explícitas admite cualquier rango.
     */
    @GetMapping("/history-report")
    @PreAuthorize(REPORT_ROLE)
    public List<HistoricalPackageReportEntry> getHistoricalReport(
            @RequestParam(name = "startDate", required = false) String startDate,
            @RequestParam(name = "endDate", required = false) String endDate) {
        LocalDate from = startDate == null
                ? PackageHistoryRetentionPolicy.earliestGuaranteedDate(LocalDate.now())
                : parseDate(startDate, "startDate");
        LocalDate to = endDate == null ? LocalDate.now() : parseDate(endDate, "endDate");

        if (from.isAfter(to)) {
            throw new InvalidHistoricalReportRangeException("startDate must not be after endDate");
        }
        return service.between(from, to);
    }

    private static LocalDate parseDate(String value, String field) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new InvalidHistoricalReportRangeException(
                    field + " must use the ISO date format yyyy-MM-dd");
        }
    }

    @ExceptionHandler(InvalidHistoricalReportRangeException.class)
    public ResponseEntity<ApiError> manejarRangoInvalido(InvalidHistoricalReportRangeException ex) {
        ApiError error = ApiError.builder()
                .code("VALIDATION_ERROR")
                .message(ex.getMessage())
                .status(HttpStatus.BAD_REQUEST.value())
                .build();
        return ResponseEntity.badRequest().body(error);
    }
}
