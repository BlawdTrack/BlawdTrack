package com.blawdgourmet.blawdtrack.packages.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.blawdgourmet.blawdtrack.audit.model.AuditAction;
import com.blawdgourmet.blawdtrack.audit.model.AuditCategory;
import com.blawdgourmet.blawdtrack.couriers.model.Courier;
import com.blawdgourmet.blawdtrack.packages.dto.HistoricalPackageReportEntry;
import com.blawdgourmet.blawdtrack.packages.model.DeliveryPackage;
import com.blawdgourmet.blawdtrack.packages.repository.HistoricalPackageReportRepository;
import com.blawdgourmet.blawdtrack.packages.repository.HistoricalPackageReportRepository.PackageLastChange;
import com.blawdgourmet.blawdtrack.packages.service.HistoricalPackageReportService;

import lombok.RequiredArgsConstructor;

/** Implementación del reporte histórico de paquetes sobre datos conservados en paquetes y auditorías. */
@Service
@RequiredArgsConstructor
public class HistoricalPackageReportServiceImpl implements HistoricalPackageReportService {

    private static final Collection<String> PACKAGE_ACTIONS = AuditAction.codesOf(AuditCategory.PACKAGE);
    private static final BigDecimal ZERO_COST = new BigDecimal("0.00");

    private final HistoricalPackageReportRepository reports;

    @Override
    @Transactional(readOnly = true)
    public List<HistoricalPackageReportEntry> between(LocalDate startDate, LocalDate endDate) {
        LocalDateTime from = startDate.atStartOfDay();
        LocalDateTime to = endDate.plusDays(1).atStartOfDay();

        List<PackageLastChange> changes = reports.findLastChangesBetween(from, to, PACKAGE_ACTIONS);
        Map<Long, DeliveryPackage> byId = reports.findPackagesByIds(
                changes.stream().map(PackageLastChange::packageId).toList());

        List<HistoricalPackageReportEntry> entries = new ArrayList<>();
        for (PackageLastChange change : changes) {
            DeliveryPackage pkg = byId.get(change.packageId());
            if (pkg != null) {
                entries.add(toEntry(pkg, change.lastStatusChangeAt()));
            }
        }
        entries.sort(Comparator.comparing(HistoricalPackageReportEntry::lastStatusChangeAt).reversed()
                .thenComparing(HistoricalPackageReportEntry::shipmentNumber));
        return entries;
    }

    private static HistoricalPackageReportEntry toEntry(DeliveryPackage pkg, LocalDateTime lastStatusChangeAt) {
        Courier courier = pkg.getAssignedCourier();
        return new HistoricalPackageReportEntry(
                pkg.getShipmentNumber(),
                pkg.getCustomerName(),
                courier == null || courier.getUser() == null ? null : courier.getUser().getFullName(),
                pkg.getStatus(),
                totalCost(pkg),
                lastStatusChangeAt);
    }

    private static BigDecimal totalCost(DeliveryPackage pkg) {
        BigDecimal sum = pkg.getItems().stream()
                .map(item -> item.getQuantity().multiply(
                        item.getUnitPrice() == null ? BigDecimal.ZERO : item.getUnitPrice()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.setScale(2, RoundingMode.HALF_UP);
    }
}
