package com.blawdgourmet.blawdtrack.packages.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.blawdgourmet.blawdtrack.audit.model.AuditAction;
import com.blawdgourmet.blawdtrack.audit.model.AuditCategory;
import com.blawdgourmet.blawdtrack.audit.model.AuditLog;
import com.blawdgourmet.blawdtrack.couriers.model.Courier;
import com.blawdgourmet.blawdtrack.packages.dto.PackageWorkloadEntry;
import com.blawdgourmet.blawdtrack.packages.dto.PackageWorkloadFilter;
import com.blawdgourmet.blawdtrack.packages.model.DeliveryPackage;
import com.blawdgourmet.blawdtrack.packages.model.DeliveryPackageItem;
import com.blawdgourmet.blawdtrack.packages.repository.PackageWorkloadAuditRepository;
import com.blawdgourmet.blawdtrack.packages.repository.PackageWorkloadRepository;
import com.blawdgourmet.blawdtrack.packages.service.PackageWorkloadService;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;

/**
 * Combina los filtros opcionales de mensajero, estado y rango de fechas en una sola consulta, y completa
 * el costo total y la fecha del último cambio de estado sin consultas por paquete (HU-020).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PackageWorkloadServiceImpl implements PackageWorkloadService {

    private static final Collection<String> STATUS_CHANGE_ACTIONS = AuditAction.codesOf(AuditCategory.PACKAGE);
    private static final int AUDIT_BATCH_SIZE = 500;
    private static final BigDecimal ZERO_COST = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private static final Comparator<PackageWorkloadEntry> NEWEST_CHANGE_FIRST = Comparator
            .comparing(PackageWorkloadEntry::lastStatusChangeAt,
                    Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(PackageWorkloadEntry::shipmentNumber,
                    Comparator.nullsLast(Comparator.naturalOrder()));

    private final PackageWorkloadRepository packages;
    private final PackageWorkloadAuditRepository auditLogs;

    @Override
    public List<PackageWorkloadEntry> list(PackageWorkloadFilter filter) {
        List<DeliveryPackage> found = packages.findAll(specificationFor(filter));
        Map<Long, LocalDateTime> lastChanges = lastStatusChangesFor(found);
        return found.stream()
                .map(pkg -> toEntry(pkg, lastChanges.get(pkg.getId())))
                .sorted(NEWEST_CHANGE_FIRST)
                .toList();
    }

    private static Specification<DeliveryPackage> specificationFor(PackageWorkloadFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.courierId() != null) {
                predicates.add(cb.equal(root.join("assignedCourier").get("id"), filter.courierId()));
            }
            if (filter.status() != null) {
                predicates.add(cb.equal(root.get("status"), filter.status()));
            }
            if (filter.startDate() != null) {
                predicates.add(changeSince(root, query, cb, filter.startDate().atStartOfDay()));
            }
            if (filter.endDate() != null) {
                predicates.add(changeBefore(root, query, cb, filter.endDate().plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Predicate changeSince(Root<DeliveryPackage> root, CriteriaQuery<?> query,
                                         CriteriaBuilder cb, LocalDateTime start) {
        return cb.greaterThanOrEqualTo(lastStatusChangeSubquery(root, query, cb), start);
    }

    private static Predicate changeBefore(Root<DeliveryPackage> root, CriteriaQuery<?> query,
                                          CriteriaBuilder cb, LocalDateTime exclusiveEnd) {
        return cb.lessThan(lastStatusChangeSubquery(root, query, cb), exclusiveEnd);
    }

    private static Subquery<LocalDateTime> lastStatusChangeSubquery(
            Root<DeliveryPackage> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        Subquery<LocalDateTime> subquery = query.subquery(LocalDateTime.class);
        Root<AuditLog> audit = subquery.from(AuditLog.class);
        subquery.select(cb.greatest(audit.<LocalDateTime>get("timestamp")))
                .where(cb.equal(audit.get("packageId"), root.get("id")),
                        audit.get("action").in(STATUS_CHANGE_ACTIONS));
        return subquery;
    }

    private Map<Long, LocalDateTime> lastStatusChangesFor(List<DeliveryPackage> found) {
        List<Long> ids = found.stream().map(DeliveryPackage::getId).toList();
        Map<Long, LocalDateTime> timestamps = new HashMap<>();
        for (int from = 0; from < ids.size(); from += AUDIT_BATCH_SIZE) {
            List<Long> batch = ids.subList(from, Math.min(from + AUDIT_BATCH_SIZE, ids.size()));
            auditLogs.findLastStatusChangeTimestamps(batch, STATUS_CHANGE_ACTIONS)
                    .forEach(row -> timestamps.put((Long) row[0], (LocalDateTime) row[1]));
        }
        return timestamps;
    }

    private static PackageWorkloadEntry toEntry(DeliveryPackage pkg, LocalDateTime lastChange) {
        Courier courier = pkg.getAssignedCourier();
        String courierName = courier != null && courier.getUser() != null
                ? courier.getUser().getFullName()
                : null;
        return new PackageWorkloadEntry(
                pkg.getShipmentNumber(),
                pkg.getCustomerName(),
                courierName,
                pkg.getStatus(),
                totalCostOf(pkg),
                lastChange);
    }

    private static BigDecimal totalCostOf(DeliveryPackage pkg) {
        return pkg.getItems().stream()
                .map(PackageWorkloadServiceImpl::itemCost)
                .reduce(ZERO_COST, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal itemCost(DeliveryPackageItem item) {
        if (item.getQuantity() == null || item.getUnitPrice() == null) {
            return BigDecimal.ZERO;
        }
        return item.getQuantity().multiply(item.getUnitPrice());
    }
}
