package com.blawdgourmet.blawdtrack.packages.controller;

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
import com.blawdgourmet.blawdtrack.packages.dto.PackageWorkloadEntry;
import com.blawdgourmet.blawdtrack.packages.exception.InvalidWorkloadFilterException;
import com.blawdgourmet.blawdtrack.packages.search.PackageWorkloadFilterParser;
import com.blawdgourmet.blawdtrack.packages.service.PackageWorkloadService;
import com.blawdgourmet.blawdtrack.users.constant.RoleName;

import lombok.RequiredArgsConstructor;

/**
 * Listado completo y resumido de la carga de trabajo de los mensajeros (HU-020 / T01).
 * Accesible para el Administrador de Ventas y el Super Usuario, igual que el resto de consultas de paquetes.
 */
@RestController
@RequestMapping("/api/v1/packages")
@RequiredArgsConstructor
public class PackageWorkloadController {

    private static final String WORKLOAD_ROLE =
            "hasAnyRole('" + RoleName.SALES_ADMIN + "', '" + RoleName.SUPER_USER + "')";

    private final PackageWorkloadService workloadService;
    private final PackageWorkloadFilterParser filterParser;

    /**
     * Consulta los paquetes que cumplen todos los filtros indicados.
     *
     * @param courierId id del mensajero (opcional; sin valor incluye a todos, incluso paquetes sin asignar)
     * @param status estado (opcional; nombre del enum o código en español, p. ej. {@code PENDIENTE},
     *               {@code EN_TRANSITO} o {@code EN TRÁNSITO})
     * @param startDate fecha de inicio inclusiva del último cambio de estado, {@code yyyy-MM-dd} (opcional)
     * @param endDate fecha de fin inclusiva del último cambio de estado, {@code yyyy-MM-dd} (opcional)
     */
    @GetMapping("/courier-workload")
    @PreAuthorize(WORKLOAD_ROLE)
    public List<PackageWorkloadEntry> getCourierWorkload(
            @RequestParam(name = "courierId", required = false) String courierId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "startDate", required = false) String startDate,
            @RequestParam(name = "endDate", required = false) String endDate) {
        return workloadService.list(filterParser.parse(courierId, status, startDate, endDate));
    }

    @ExceptionHandler(InvalidWorkloadFilterException.class)
    public ResponseEntity<ApiError> invalidFilter(InvalidWorkloadFilterException ex) {
        return ResponseEntity.badRequest().body(ApiError.builder()
                .code("VALIDATION_ERROR")
                .message(ex.getMessage())
                .status(HttpStatus.BAD_REQUEST.value())
                .build());
    }
}
