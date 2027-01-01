-- HU-020 T02: el historial de paquetes se conserva al menos 6 meses y los reportes sobre ese
-- historial se generan filtrando por fecha_hora. Este indice evita recorrer toda la tabla
-- auditorias al consultar rangos historicos (por ejemplo, los ultimos 6 meses).
CREATE INDEX idx_auditorias_fecha_hora ON auditorias (fecha_hora, id);
