package com.blawdgourmet.blawdtrack.packages.search;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.blawdgourmet.blawdtrack.packages.dto.PackageWorkloadFilter;
import com.blawdgourmet.blawdtrack.packages.exception.InvalidWorkloadFilterException;
import com.blawdgourmet.blawdtrack.packages.model.PackageStatus;

/**
 * Convierte los parámetros de texto de la consulta de carga de trabajo (HU-020) en filtros tipados.
 * Los parámetros vacíos se tratan como "sin filtro"; cualquier valor mal formado se rechaza con 400.
 */
@Component
public class PackageWorkloadFilterParser {

    public PackageWorkloadFilter parse(String courierId, String status, String startDate, String endDate) {
        Long parsedCourierId = parseCourierId(courierId);
        PackageStatus parsedStatus = parseStatus(status);
        LocalDate from = parseDate(startDate, "startDate");
        LocalDate to = parseDate(endDate, "endDate");
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidWorkloadFilterException("startDate no puede ser posterior a endDate");
        }
        return new PackageWorkloadFilter(parsedCourierId, parsedStatus, from, to);
    }

    private static Long parseCourierId(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        try {
            long id = Long.parseLong(raw.trim());
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            // Se traduce a un error de validación con mensaje de dominio.
        }
        throw new InvalidWorkloadFilterException("courierId debe ser el identificador numérico de un mensajero");
    }

    private static PackageStatus parseStatus(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        String normalized = normalize(raw);
        return Arrays.stream(PackageStatus.values())
                .filter(candidate -> candidate.name().equals(normalized)
                        || candidate.getCode().equals(normalized))
                .findFirst()
                .orElseThrow(() -> new InvalidWorkloadFilterException(
                        "Estado no válido. Use PENDIENTE, ASIGNADO, ENVIADO, EN_TRANSITO, ENTREGADO o NO_ENTREGADO"));
    }

    private static LocalDate parseDate(String raw, String field) {
        if (isBlank(raw)) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ignored) {
            throw new InvalidWorkloadFilterException(field + " debe tener el formato yyyy-MM-dd");
        }
    }

    private static String normalize(String value) {
        String withoutAccents = Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return withoutAccents.toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
