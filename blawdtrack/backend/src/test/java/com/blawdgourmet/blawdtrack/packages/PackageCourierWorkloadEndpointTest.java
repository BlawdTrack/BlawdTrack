package com.blawdgourmet.blawdtrack.packages;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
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
import com.blawdgourmet.blawdtrack.packages.repository.DeliveryPackageSearchRepository;
import com.blawdgourmet.blawdtrack.users.constant.RoleName;
import com.blawdgourmet.blawdtrack.users.model.User;
import com.blawdgourmet.blawdtrack.users.model.UserStatus;
import com.blawdgourmet.blawdtrack.users.repository.RoleRepository;
import com.blawdgourmet.blawdtrack.users.repository.UserRepository;

/** HU-020 / T01: endpoint del listado resumido de paquetes filtrable por mensajero, estado y fechas. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PackageCourierWorkloadEndpointTest {

    private static final String URL = "/api/v1/packages/courier-workload";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwt;
    @Autowired private UserRepository users;
    @Autowired private RoleRepository roles;
    @Autowired private CourierRepository couriers;
    @Autowired private DeliveryPackageSearchRepository packages;
    @Autowired private AuditLogRepository auditLogs;

    private final AtomicInteger sequence = new AtomicInteger(1);
    private Courier courierAna;
    private Courier courierBeto;
    private User actor;

    @BeforeEach
    void setUp() {
        auditLogs.deleteAll();
        packages.deleteAll();

        actor = newUser("Administrador Carga", RoleName.SALES_ADMIN);
        courierAna = newCourier("Ana");
        courierBeto = newCourier("Beto");

        DeliveryPackage first = newPackage("ENV-W001", "Cliente Uno", courierAna, PackageStatus.ASSIGNED,
                List.of(item(2, "10.50"), item(3, "5.00")));
        registerEvent(first, AuditAction.PACKAGE_CREATED, LocalDateTime.of(2026, 6, 10, 10, 0));
        registerEvent(first, AuditAction.PACKAGE_STATUS_CHANGED, LocalDateTime.of(2026, 6, 15, 14, 30));

        DeliveryPackage second = newPackage("ENV-W002", "Cliente Dos", courierAna, PackageStatus.DELIVERED,
                List.of());
        registerEvent(second, AuditAction.PACKAGE_STATUS_CHANGED, LocalDateTime.of(2026, 6, 20, 9, 15));

        DeliveryPackage third = newPackage("ENV-W003", "Cliente Tres", courierBeto, PackageStatus.IN_TRANSIT,
                List.of(item(1, "12.25")));
        registerEvent(third, AuditAction.PACKAGE_CREATED, LocalDateTime.of(2026, 6, 12, 8, 0));

        newPackage("ENV-W004", "Cliente Cuatro", null, PackageStatus.PENDING, List.of());
    }

    @Test
    void sinTokenRespondeNoAutorizado() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void mensajeroNoPuedeConsultarNiConFiltrosInvalidos() throws Exception {
        mvc.perform(get(URL).param("startDate", "no-es-fecha")
                        .header("Authorization", bearer(RoleName.COURIER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void administradorDeVentasYSuperUsuarioPuedenConsultar() throws Exception {
        mvc.perform(get(URL).header("Authorization", bearer(RoleName.SALES_ADMIN)))
                .andExpect(status().isOk());
        mvc.perform(get(URL).header("Authorization", bearer(RoleName.SUPER_USER)))
                .andExpect(status().isOk());
    }

    @Test
    void sinFiltrosDevuelveTodosLosPaquetesConElResumenSolicitado() throws Exception {
        String token = bearer(RoleName.SALES_ADMIN);
        mvc.perform(get(URL).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].shipmentNumber").value("ENV-W002"))
                .andExpect(jsonPath("$[0].customerName").value("Cliente Dos"))
                .andExpect(jsonPath("$[0].assignedCourier").value("Mensajero Ana"))
                .andExpect(jsonPath("$[0].status").value("DELIVERED"))
                .andExpect(jsonPath("$[0].totalCost").value(0.00))
                .andExpect(jsonPath("$[0].lastStatusChangeAt").value("2026-06-20T09:15:00"))
                .andExpect(jsonPath("$[1].shipmentNumber").value("ENV-W001"))
                .andExpect(jsonPath("$[1].totalCost").value(36.00))
                .andExpect(jsonPath("$[1].lastStatusChangeAt").value("2026-06-15T14:30:00"))
                .andExpect(jsonPath("$[2].shipmentNumber").value("ENV-W003"))
                .andExpect(jsonPath("$[2].assignedCourier").value("Mensajero Beto"))
                .andExpect(jsonPath("$[2].totalCost").value(12.25))
                .andExpect(jsonPath("$[3].shipmentNumber").value("ENV-W004"))
                .andExpect(jsonPath("$[3].assignedCourier").doesNotExist())
                .andExpect(jsonPath("$[3].totalCost").value(0.00))
                .andExpect(jsonPath("$[3].lastStatusChangeAt").doesNotExist());
    }

    @Test
    void filtroPorMensajeroDevuelveSoloSusPaquetes() throws Exception {
        mvc.perform(get(URL).param("courierId", courierAna.getId().toString())
                        .header("Authorization", bearer(RoleName.SALES_ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].assignedCourier").value(
                        org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("Mensajero Ana"))));

        mvc.perform(get(URL).param("courierId", "999999")
                        .header("Authorization", bearer(RoleName.SALES_ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void filtroPorEstadoAceptaCodigosEnEspanolYNombresDelEnum() throws Exception {
        String token = bearer(RoleName.SALES_ADMIN);

        mvc.perform(get(URL).param("status", "PENDIENTE").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].shipmentNumber").value("ENV-W004"));

        mvc.perform(get(URL).param("status", "en tránsito").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].shipmentNumber").value("ENV-W003"));

        mvc.perform(get(URL).param("status", "DELIVERED").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].shipmentNumber").value("ENV-W002"));
    }

    @Test
    void combinaMensajeroEstadoYRangoDeFechasInclusivo() throws Exception {
        String token = bearer(RoleName.SALES_ADMIN);
        String courier = courierAna.getId().toString();

        mvc.perform(get(URL).param("courierId", courier).param("status", "ASIGNADO")
                        .param("startDate", "2026-06-15").param("endDate", "2026-06-15")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].shipmentNumber").value("ENV-W001"));

        mvc.perform(get(URL).param("courierId", courier)
                        .param("startDate", "2026-06-15").param("endDate", "2026-06-20")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        mvc.perform(get(URL).param("courierId", courier).param("status", "DELIVERED")
                        .param("startDate", "2026-06-10").param("endDate", "2026-06-14")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void cadaLimiteDeFechaSeAplicaPorSeparado() throws Exception {
        String token = bearer(RoleName.SALES_ADMIN);

        mvc.perform(get(URL).param("startDate", "2026-06-16").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].shipmentNumber").value("ENV-W002"));

        mvc.perform(get(URL).param("endDate", "2026-06-14").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].shipmentNumber").value("ENV-W003"));

        mvc.perform(get(URL).param("endDate", "2026-06-15").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].shipmentNumber").value(
                        org.hamcrest.Matchers.containsInAnyOrder("ENV-W001", "ENV-W003")));
    }

    @Test
    void filtrosInvalidosRespondenErrorDeValidacion() throws Exception {
        String token = bearer(RoleName.SALES_ADMIN);

        mvc.perform(get(URL).param("startDate", "15/06/2026").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(get(URL).param("startDate", "2026-06-20").param("endDate", "2026-06-10")
                        .header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(get(URL).param("status", "INVENTADO").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(get(URL).param("courierId", "abc").header("Authorization", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private User newUser(String name, String roleName) {
        int n = sequence.getAndIncrement();
        return users.saveAndFlush(User.builder()
                .documentType(DocumentType.CEDULA)
                .documentNumber(String.format("900000%04d", n))
                .fullName(name)
                .email("workload-" + name.toLowerCase().replace(" ", "-") + "-" + n + "@example.test")
                .passwordHash("unused")
                .status(UserStatus.ACTIVE)
                .role(roles.findByName(roleName).orElseThrow())
                .build());
    }

    private Courier newCourier(String name) {
        int n = sequence.getAndIncrement();
        User user = newUser("Mensajero " + name, RoleName.COURIER);
        return couriers.saveAndFlush(Courier.builder()
                .user(user)
                .schedule("Lunes a viernes")
                .maxPackageWeightKg(new BigDecimal("20.00"))
                .build());
    }

    private DeliveryPackage newPackage(String shipmentNumber, String customerName, Courier courier,
                                       PackageStatus status, List<DeliveryPackageItem> items) {
        DeliveryPackage pkg = DeliveryPackage.builder()
                .shipmentNumber(shipmentNumber)
                .customerName(customerName)
                .assignedCourier(courier)
                .status(status)
                .build();
        items.forEach(pkg::addItem);
        return packages.saveAndFlush(pkg);
    }

    private DeliveryPackageItem item(int quantity, String unitPrice) {
        return DeliveryPackageItem.builder()
                .quantity(BigDecimal.valueOf(quantity))
                .unitPrice(new BigDecimal(unitPrice))
                .build();
    }

    private void registerEvent(DeliveryPackage pkg, AuditAction action, LocalDateTime timestamp) {
        auditLogs.saveAndFlush(AuditLog.builder()
                .actor(actor)
                .action(action.getCode())
                .packageId(pkg.getId())
                .shipmentNumber(pkg.getShipmentNumber())
                .previousStatus(null)
                .newStatus(pkg.getStatus().name())
                .timestamp(timestamp)
                .build());
    }

    private String bearer(String roleName) {
        User user = newUser("Actor " + roleName, roleName);
        return "Bearer " + jwt.generateToken(new UserPrincipal(user));
    }
}
