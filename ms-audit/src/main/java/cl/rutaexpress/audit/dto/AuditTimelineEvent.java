package cl.rutaexpress.audit.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditTimelineEvent(
        String type,
        UUID eventId,
        Instant timestamp,
        String traceId,
        String correlationId,
        UUID shipmentId,
        String actor,
        String source,
        String estadoAnterior,
        String estadoNuevo
) {
}