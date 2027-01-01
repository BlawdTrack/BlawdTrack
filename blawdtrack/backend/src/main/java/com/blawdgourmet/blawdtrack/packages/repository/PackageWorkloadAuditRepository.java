package com.blawdgourmet.blawdtrack.packages.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.blawdgourmet.blawdtrack.audit.model.AuditLog;

/** Último evento de cambio de estado por paquete (tabla {@code auditorias}), consultado en lote. */
public interface PackageWorkloadAuditRepository extends JpaRepository<AuditLog, Long> {

    @Query("select a.packageId, max(a.timestamp) from AuditLog a "
            + "where a.packageId in :packageIds and a.action in :actions "
            + "group by a.packageId")
    List<Object[]> findLastStatusChangeTimestamps(
            @Param("packageIds") Collection<Long> packageIds,
            @Param("actions") Collection<String> actions);
}
