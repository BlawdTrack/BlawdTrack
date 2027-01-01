package com.blawdgourmet.blawdtrack.packages.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Repository;

import com.blawdgourmet.blawdtrack.packages.model.DeliveryPackage;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

/**
 * Consultas de solo lectura para generar reportes sobre el historial conservado de paquetes.
 * La fecha de referencia es la de los eventos de auditoría, que es donde se registra la línea de
 * tiempo del paquete sin límite de antigüedad.
 */
@Repository
@RequiredArgsConstructor
public class HistoricalPackageReportRepository {

    private final EntityManager entityManager;

    /** Último cambio de estado por paquete dentro del rango [from, to), sin límite de antigüedad. */
    public List<PackageLastChange> findLastChangesBetween(
            LocalDateTime from, LocalDateTime to, Collection<String> actions) {
        List<Object[]> rows = entityManager.createQuery(
                        "select a.packageId, max(a.timestamp) from AuditLog a "
                                + "where a.packageId is not null and a.action in :actions "
                                + "group by a.packageId "
                                + "having max(a.timestamp) >= :from and max(a.timestamp) < :to "
                                + "order by max(a.timestamp) desc, a.packageId asc",
                        Object[].class)
                .setParameter("actions", actions)
                .setParameter("from", from)
                .setParameter("to", to)
                .getResultList();

        return rows.stream()
                .map(row -> new PackageLastChange((Long) row[0], (LocalDateTime) row[1]))
                .toList();
    }

    /** Carga los paquetes y sus relaciones necesarias en una sola consulta, sin paginación ni corte por fecha. */
    public Map<Long, DeliveryPackage> findPackagesByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return entityManager.createQuery(
                        "select distinct p from DeliveryPackage p "
                                + "left join fetch p.assignedCourier c "
                                + "left join fetch c.user "
                                + "left join fetch p.items "
                                + "where p.id in :ids",
                        DeliveryPackage.class)
                .setParameter("ids", ids)
                .getResultList()
                .stream()
                .collect(Collectors.toMap(DeliveryPackage::getId, Function.identity()));
    }

    public record PackageLastChange(Long packageId, LocalDateTime lastStatusChangeAt) {
    }
}
