package com.blawdgourmet.blawdtrack.packages.exception;

/** Excepción de validación del rango de fechas solicitado para un reporte histórico de paquetes. */
public class InvalidHistoricalReportRangeException extends IllegalArgumentException {

    public InvalidHistoricalReportRangeException(String message) {
        super(message);
    }
}
