package cl.rutaexpress.audit.dto;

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
    String source,
    String actorName
) {
    public ShipmentEvent(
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
            String source) {
        this(
                type,
                eventId,
                timestamp,
                traceId,
                correlationId,
                shipmentId,
                productoId,
                estadoAnterior,
                estadoNuevo,
                shipmentCreatedAt,
                actorId,
                source,
                null);
    }
}