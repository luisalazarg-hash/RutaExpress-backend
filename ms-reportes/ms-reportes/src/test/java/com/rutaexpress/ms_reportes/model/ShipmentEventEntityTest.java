
package com.rutaexpress.ms_reportes.model;

import com.rutaexpress.ms_reportes.dto.ShipmentEvent;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShipmentEventEntityTest {

    @Test
    void debeConservarTodosLosCamposDelEvento() {

        ShipmentEvent event = new ShipmentEvent(
                "shipment.status.changed",
                UUID.randomUUID(),
                Instant.parse("2026-12-01T13:00:00Z"),
                "trace-001",
                "correlation-001",
                UUID.randomUUID(),
                UUID.randomUUID(),
                "EN_PREPARACION",
                "EN_RUTA",
                Instant.parse("2026-12-01T12:00:00Z"),
                "actor-001",
                "ms-envios"
        );

        ShipmentEventEntity entity =
                new ShipmentEventEntity(event);

        assertAll(
                () -> assertEquals(
                        event.eventId(), entity.getEventId()
                ),
                () -> assertEquals(
                        event.type(), entity.getType()
                ),
                () -> assertEquals(
                        event.timestamp(), entity.getTimestamp()
                ),
                () -> assertEquals(
                        event.traceId(), entity.getTraceId()
                ),
                () -> assertEquals(
                        event.correlationId(),
                        entity.getCorrelationId()
                ),
                () -> assertEquals(
                        event.shipmentId(), entity.getShipmentId()
                ),
                () -> assertEquals(
                        event.productoId(), entity.getProductoId()
                ),
                () -> assertEquals(
                        event.estadoAnterior(),
                        entity.getEstadoAnterior()
                ),
                () -> assertEquals(
                        event.estadoNuevo(), entity.getEstadoNuevo()
                ),
                () -> assertEquals(
                        event.shipmentCreatedAt(),
                        entity.getShipmentCreatedAt()
                ),
                () -> assertEquals(
                        event.actorId(), entity.getActorId()
                ),
                () -> assertEquals(
                        event.source(), entity.getSource()
                )
        );

        assertEquals(event, entity.toModel());
    }

    @Test
    void debeConservarCamposOpcionalesNulos() {

        ShipmentEvent event = new ShipmentEvent(
                "shipment.created",
                UUID.randomUUID(),
                Instant.parse("2026-12-01T12:00:01Z"),
                "trace-002",
                "correlation-002",
                UUID.randomUUID(),
                null,
                null,
                "CREADO",
                Instant.parse("2026-12-01T12:00:00Z"),
                "actor-002",
                "ms-envios"
        );

        ShipmentEventEntity entity =
                new ShipmentEventEntity(event);

        assertNull(entity.getProductoId());
        assertNull(entity.getEstadoAnterior());

        assertEquals(event, entity.toModel());
    }
}
