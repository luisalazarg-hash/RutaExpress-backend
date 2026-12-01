package com.rutaexpress.ms_reportes.dto;

import java.time.Instant;
import java.util.UUID;

public record ShipmentEvent(
    String type,
    UUID eventId,
    Instant timestamp,
    String traceId,
    String correlationId,
    UUID shipmentId,
    UUID productoId,
    String estadoAnterior,
    String estadoNuevo,
    Instant shipmentCreatedAt,
    String actorId,
    String source
) {
}