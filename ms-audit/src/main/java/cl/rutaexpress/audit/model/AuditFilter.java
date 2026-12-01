
package cl.rutaexpress.audit.model;

import java.time.Instant;

public record AuditFilter(
        String actor,
        AuditEventType type,
        Instant from,
        Instant to,
        String source
) {

    public boolean matches(AuditEvent event) {

        return (actor == null || actor.equals(event.actor()))
                && matchesType(event)
                && (source == null || source.equals(event.source()))
                && (from == null || !event.timestamp().isBefore(from))
                && (to == null || !event.timestamp().isAfter(to));
    }

    private boolean matchesType(AuditEvent event) {

        if (type == null) {
            return true;
        }

        // Compatibilidad con los registros anteriores.
        if (type.name().equals(event.type())) {
            return true;
        }

        // Compatibilidad con los nuevos eventos Kafka.
        if ("shipment.created".equals(event.type())) {
            return type == AuditEventType.CREATED;
        }

        if (!"shipment.status.changed".equals(event.type())) {
            return false;
        }

        return switch (type) {

            case IN_ROUTE ->
                    "EN_RUTA".equals(event.estadoNuevo());

            case DELIVERED ->
                    "ENTREGADO".equals(event.estadoNuevo());

            case CANCELLED ->
                    "CANCELADO".equals(event.estadoNuevo());

            case UPDATED -> true;

            default -> false;
        };
    }
}
