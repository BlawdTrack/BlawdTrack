package com.blawdgourmet.blawdtrack.packages;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.blawdgourmet.blawdtrack.audit.model.AuditAction;
import com.blawdgourmet.blawdtrack.audit.model.AuditLog;
import com.blawdgourmet.blawdtrack.audit.repository.AuditLogRepository;
import com.blawdgourmet.blawdtrack.auth.security.JwtService;
import com.blawdgourmet.blawdtrack.auth.security.UserPrincipal;
import com.blawdgourmet.blawdtrack.common.model.DocumentType;
import com.blawdgourmet.blawdtrack.couriers.model.Courier;
import com.blawdgourmet.blawdtrack.couriers.repository.CourierRepository;
import com.blawdgourmet.blawdtrack.packages.model.DeliveryPackage;
import com.blawdgourmet.blawdtrack.packages.model.DeliveryPackageItem;
import com.blawdgourmet.blawdtrack.packages.model.PackageStatus;
import com.blawdgourmet.blawdtrack.packages.repository.DeliveryPackageRepository;
import com.blawdgourmet.blawdtrack.packages.retention.PackageHistoryRetentionPolicy;
import com.blawdgourmet.blawdtrack.users.constant.RoleName;
import com.blawdgourmet.blawdtrack.users.model.User;
import com.blawdgourmet.blawdtrack.users.model.UserStatus;
import com.blawdgourmet.blawdtrack.users.repository.RoleRepository;
import com.blawdgourmet.blawdtrack.users.repository.UserRepository;

/**
 * HU-020 T02: conservación y recuperación del historial de paquetes con al menos 6 meses de
 * antigüedad, tanto en el reporte histórico como en el historial individual del paquete.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PackageHistoricalRetentionTest {

    private static final String REPORT_URL = "/api/v1/packages/history-report";
    private static final String SIX_MONTHS_SHIPMENT = "ENV-HIST-6M";
    private static final String SEVEN_MONTHS_SHIPMENT = "ENV-HIST-7M";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwt;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private CourierRepository couriers;
    @Autowired private DeliveryPackageRepository packages;
    @Autowired private AuditLogRepository auditLogs;

    private final AtomicInteger sequence = new AtomicInteger(1);
    private User admin;
    private User superUser;
    private User courierUser;
    private Courier courier;
    private LocalDateTime sixMonthsAgo;
    private LocalDateTime sevenMonthsAgo;

    @BeforeEach
    void setUp() {
        admin = user(RoleName.SALES_ADMIN, "admin-hist");
        superUser = user(RoleName.SUPER_USER, "super-hist");
        courierUser = user(RoleName.COURIER, "mensajero-hist");
        courier = couriers.saveAndFlush(Courier.builder()
                .user(courierUser)
                .schedule("Lunes a viernes")
                .maxPackageWeightKg(new BigDecimal("20.00"))
                .build());

        sixMonthsAgo = PackageHistoryRetentionPolicy.earliestGuaranteedDate(LocalDate.now()).atTime(14, 30);
        sevenMonthsAgo = sixMonthsAgo.minusMonths(1).minusDays(1).withHour(10).withMinute(15);
        historicalPackage(SIX_MONTHS_SHIPMENT, sixMonthsAgo);
        historicalPackage(SEVEN_MONTHS_SHIPMENT, sevenMonthsAgo);
    }

    @Test
    void sinParametrosElReporteRecuperaPaquetesDeHastaSeisMesesDeAntiguedad() throws Exception {
        mvc.perform(get(REPORT_URL).header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.shipmentNumber == '" + SIX_MONTHS_SHIPMENT + "')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.shipmentNumber == '" + SEVEN_MONTHS_SHIPMENT + "')]").isEmpty());

    }

    @Test
    void elReporteDevuelveTodosLosCamposDelResumenHistorico() throws Exception {
        mvc.perform(get(REPORT_URL).header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].shipmentNumber").value(SIX_MONTHS_SHIPMENT))
                .andExpect(jsonPath("$[0].customerName").value("Cliente Histórico"))
                .andExpect(jsonPath("$[0].assignedCourier").value("Mensajero Histórico"))
                .andExpect(jsonPath("$[0].status").value("DELIVERED"))
                .andExpect(jsonPath("$[0].totalCost").value(36.00))
                .andExpect(jsonPath("$[0].lastStatusChangeAt")
                        .value(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(sixMonthsAgo)));
    }

    @Test
    void unRangoExplicitoRecuperaPaquetesMasAntiguosQueSeisMeses() throws Exception {
        String from = sevenMonthsAgo.toLocalDate().minusDays(5).toString();
        String to = sixMonthsAgo.toLocalDate().plusDays(1).toString();

        mvc.perform(get(REPORT_URL)
                        .param("startDate", from)
                        .param("endDate", to)
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.shipmentNumber == '" + SIX_MONTHS_SHIPMENT + "')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.shipmentNumber == '" + SEVEN_MONTHS_SHIPMENT + "')]").isNotEmpty());
    }

    @Test
    void elHistorialIndividualTambienConservaEventosDeMasDeSeisMeses() throws Exception {
        mvc.perform(get("/api/v1/packages/" + SEVEN_MONTHS_SHIPMENT + "/history")
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].timestamp")
                        .value(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(sevenMonthsAgo)))
                .andExpect(jsonPath("$[0].newStatus").value("ENTREGADO"));
    }

    @Test
    void losLimitesDelRangoSonInclusivos() throws Exception {
        String dayOfOldEvent = sevenMonthsAgo.toLocalDate().toString();

        mvc.perform(get(REPORT_URL)
                        .param("startDate", dayOfOldEvent)
                        .param("endDate", dayOfOldEvent)
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.shipmentNumber == '" + SEVEN_MONTHS_SHIPMENT + "')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.shipmentNumber == '" + SIX_MONTHS_SHIPMENT + "')]").isEmpty());
    }

    @Test
    void superUsuarioTambienPuedeGenerarElReporteYUnMensajeroNo() throws Exception {
        mvc.perform(get(REPORT_URL).header("Authorization", "Bearer " + token(superUser)))
                .andExpect(status().isOk());
        mvc.perform(get(REPORT_URL).header("Authorization", "Bearer " + token(courierUser)))
                .andExpect(status().isForbidden());
        mvc.perform(get(REPORT_URL))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unRangoInvalidoRespondeErrorDeValidacion() throws Exception {
        mvc.perform(get(REPORT_URL)
                        .param("startDate", sixMonthsAgo.toLocalDate().toString())
                        .param("endDate", sevenMonthsAgo.toLocalDate().toString())
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mvc.perform(get(REPORT_URL)
                        .param("startDate", "no-es-fecha")
                        .header("Authorization", "Bearer " + token(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private void historicalPackage(String shipmentNumber, LocalDateTime timestamp) {
        DeliveryPackage pkg = packages.saveAndFlush(DeliveryPackage.builder()
                .shipmentNumber(shipmentNumber)
                .customerName("Cliente Histórico")
                .assignedCourier(courier)
                .status(PackageStatus.DELIVERED)
                .build());
        pkg.addItem(DeliveryPackageItem.builder()
                .name("Artículo histórico")
                .quantity(new BigDecimal("3.000"))
                .unitPrice(new BigDecimal("12.00"))
                .build());
        packages.saveAndFlush(pkg);

        auditLogs.saveAndFlush(AuditLog.builder()
                .actor(admin)
                .action(AuditAction.PACKAGE_STATUS_CHANGED.getCode())
                .packageId(pkg.getId())
                .shipmentNumber(shipmentNumber)
                .previousStatus(PackageStatus.IN_TRANSIT.getCode())
                .newStatus(PackageStatus.DELIVERED.getCode())
                .timestamp(timestamp)
                .build());
        assertThat(PackageHistoryRetentionPolicy.isWithinGuaranteedRetention(timestamp, LocalDate.now()))
                .isEqualTo(shipmentNumber.equals(SIX_MONTHS_SHIPMENT));
    }

    private User user(String role, String suffix) {
        int n = sequence.getAndIncrement();
        return users.saveAndFlush(User.builder()
                .documentType(DocumentType.CEDULA)
                .documentNumber(String.format("8-020-%04d", n))
                .fullName(suffix.equals("mensajero-hist") ? "Mensajero Histórico" : "Administrador " + suffix)
                .email(suffix + "-" + n + "@example.test")
                .passwordHash("unused")
                .status(UserStatus.ACTIVE)
                .role(roles.findByName(role).orElseThrow())
                .build());
    }

    private String token(User user) {
        return jwt.generateToken(new UserPrincipal(user));
    }
}
