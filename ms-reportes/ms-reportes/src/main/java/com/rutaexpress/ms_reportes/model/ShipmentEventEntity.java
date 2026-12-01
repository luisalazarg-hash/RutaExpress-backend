
package com.rutaexpress.ms_reportes.model;

import com.rutaexpress.ms_reportes.dto.ShipmentEvent;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "shipment_events",
        indexes = {
                @Index(
                        name = "idx_shipment_events_shipment_timestamp",
                        columnList = "shipment_id,event_timestamp"
                ),
                @Index(
                        name = "idx_shipment_events_type_timestamp",
                        columnList = "event_type,event_timestamp"
                )
        }
)
public class ShipmentEventEntity {

    @Id
    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false)
    private String type;

    @Column(name = "event_timestamp", nullable = false)
    private Instant timestamp;

    @Column(name = "trace_id", nullable = false)
    private String traceId;

    @Column(name = "correlation_id", nullable = false)
    private String correlationId;

    @Column(name = "shipment_id", nullable = false)
    private UUID shipmentId;

    @Column(name = "producto_id")
    private UUID productoId;

    @Column(name = "estado_anterior")
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false)
    private String estadoNuevo;

    @Column(name = "shipment_created_at", nullable = false)
    private Instant shipmentCreatedAt;

    @Column(name = "actor_id", nullable = false)
    private String actorId;

    @Column(name = "event_source", nullable = false)
    private String source;

    protected ShipmentEventEntity() {
    }

    public ShipmentEventEntity(ShipmentEvent event) {

        this.eventId = event.eventId();
        this.type = event.type();
        this.timestamp = event.timestamp();
        this.traceId = event.traceId();
        this.correlationId = event.correlationId();
        this.shipmentId = event.shipmentId();
        this.productoId = event.productoId();
        this.estadoAnterior = event.estadoAnterior();
        this.estadoNuevo = event.estadoNuevo();
        this.shipmentCreatedAt = event.shipmentCreatedAt();
        this.actorId = event.actorId();
        this.source = event.source();
    }


    public ShipmentEvent toModel() {

        return new ShipmentEvent(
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
                source
        );
    }



    public UUID getEventId() {
        return eventId;
    }

    public String getType() {
        return type;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getTraceId() {
        return traceId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public UUID getShipmentId() {
        return shipmentId;
    }

    public UUID getProductoId() {
        return productoId;
    }

    public String getEstadoAnterior() {
        return estadoAnterior;
    }

    public String getEstadoNuevo() {
        return estadoNuevo;
    }

    public Instant getShipmentCreatedAt() {
        return shipmentCreatedAt;
    }

    public String getActorId() {
        return actorId;
    }

    public String getSource() {
        return source;
    }
}
