
package cl.rutaexpress.audit.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEventEntity {

    @Id
    private UUID eventId;

    private UUID shipmentId;
    private String type;
    private String actor;
    @Column(name = "actor_name")
    private String actorName;
    private Instant timestamp;
    private String source;

    @Column(name = "trace_id")
    private String traceId;

    @Column(name = "correlation_id")
    private String correlationId;

    @Column(name = "estado_anterior")
    private String estadoAnterior;

    @Column(name = "estado_nuevo")
    private String estadoNuevo;

    protected AuditEventEntity() {
    }

    public AuditEventEntity(AuditEvent event) {

        this.eventId = event.eventId();
        this.shipmentId = event.shipmentId();
        this.type = event.type();
        this.actor = event.actor();
        this.actorName = event.actorName();
        this.timestamp = event.timestamp();
        this.source = event.source();

        this.traceId = event.traceId();
        this.correlationId = event.correlationId();
        this.estadoAnterior = event.estadoAnterior();
        this.estadoNuevo = event.estadoNuevo();
    }

    public AuditEvent toModel() {

        return new AuditEvent(
                eventId,
                shipmentId,
                type,
                actor,
                actorName,
                timestamp,
                source,
                traceId,
                correlationId,
                estadoAnterior,
                estadoNuevo
        );
    }

    public UUID getEventId() {
        return eventId;
    }

    public UUID getShipmentId() {
        return shipmentId;
    }

    public String getType() {
        return type;
    }

    public String getActor() {
        return actor;
    }

    public String getActorName() {
        return actorName;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getSource() {
        return source;
    }

    public String getTraceId() {
        return traceId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getEstadoAnterior() {
        return estadoAnterior;
    }

    public String getEstadoNuevo() {
        return estadoNuevo;
    }
}
