package com.blawdgourmet.blawdtrack.packages.exception;

/** Parámetro de filtro inválido en la consulta de carga de trabajo (HU-020). */
public class InvalidWorkloadFilterException extends RuntimeException {

    public InvalidWorkloadFilterException(String message) {
        super(message);
    }
}
