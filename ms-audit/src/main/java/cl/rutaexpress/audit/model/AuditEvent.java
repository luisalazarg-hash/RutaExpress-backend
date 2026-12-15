
package cl.rutaexpress.audit.model;

import java.time.Instant;
import java.util.UUID;

public record AuditEvent(
        UUID eventId,
        UUID shipmentId,
        String type,
        String actor,
        String actorName,
        Instant timestamp,
        String source,
        String traceId,
        String correlationId,
        String estadoAnterior,
        String estadoNuevo
) {

    public AuditEvent(
            UUID eventId,
            UUID shipmentId,
            String type,
            String actor,
            Instant timestamp,
            String source,
            String traceId,
            String correlationId,
            String estadoAnterior,
            String estadoNuevo
    ) {
        this(
                eventId,
                shipmentId,
                type,
                actor,
                null,
                timestamp,
                source,
                traceId,
                correlationId,
                estadoAnterior,
                estadoNuevo
        );
    }

    // Constructor compatible con los registros anteriores.
    public AuditEvent(
            UUID eventId,
            UUID shipmentId,
            String type,
            String actor,
            Instant timestamp,
            String source
    ) {
        this(
                eventId,
                shipmentId,
                type,
                actor,
                null,
                timestamp,
                source,
                null,
                null,
                null,
                null
        );
    }

    public static AuditEvent create(
            UUID shipmentId,
            String type,
            String actor,
            String source
    ) {
        return new AuditEvent(
                UUID.randomUUID(),
                shipmentId,
                type,
                actor,
                Instant.now(),
                source
        );
    }
}
