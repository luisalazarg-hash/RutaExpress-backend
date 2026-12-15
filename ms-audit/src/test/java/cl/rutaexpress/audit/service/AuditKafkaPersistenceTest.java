
package cl.rutaexpress.audit.service;

import cl.rutaexpress.audit.dto.ShipmentEvent;
import cl.rutaexpress.audit.model.AuditEvent;
import cl.rutaexpress.audit.repository.InMemoryAuditEventRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuditKafkaPersistenceTest {

    private AuditService auditService;
    private ShipmentEvent shipmentEvent;

    @BeforeEach
    void setUp() {

        InMemoryAuditEventRepository repository =
                new InMemoryAuditEventRepository();

        auditService = new AuditService(
                repository,
                repository
        );

        UUID shipmentId = UUID.randomUUID();

        shipmentEvent = new ShipmentEvent(
                "shipment.status.changed",
                UUID.randomUUID(),
                Instant.parse("2026-12-01T19:00:00Z"),
                "4bf92f3577b34da6a3ce929d0e0e4736",
                shipmentId.toString(),
                shipmentId,
                UUID.randomUUID(),
                "EN_RUTA",
                "ENTREGADO",
                Instant.parse("2026-12-01T18:00:00Z"),
                UUID.randomUUID().toString(),
                "ms-envios",
                "usuario@rutaexpress.cl"
        );
    }

    @Test
    void debeConservarDatosOriginalesDelEvento() {

        AuditEvent result =
                auditService.record(shipmentEvent);

        assertAll(
                () -> assertEquals(
                        shipmentEvent.eventId(),
                        result.eventId()
                ),
                () -> assertEquals(
                        shipmentEvent.shipmentId(),
                        result.shipmentId()
                ),
                () -> assertEquals(
                        shipmentEvent.type(),
                        result.type()
                ),
                () -> assertEquals(
                        shipmentEvent.actorId(),
                        result.actor()
                ),
                () -> assertEquals(
                        shipmentEvent.actorName(),
                        result.actorName()
                ),
                () -> assertEquals(
                        shipmentEvent.timestamp(),
                        result.timestamp()
                ),
                () -> assertEquals(
                        shipmentEvent.source(),
                        result.source()
                ),
                () -> assertEquals(
                        shipmentEvent.traceId(),
                        result.traceId()
                ),
                () -> assertEquals(
                        shipmentEvent.correlationId(),
                        result.correlationId()
                ),
                () -> assertEquals(
                        shipmentEvent.estadoAnterior(),
                        result.estadoAnterior()
                ),
                () -> assertEquals(
                        shipmentEvent.estadoNuevo(),
                        result.estadoNuevo()
                )
        );

        List<AuditEvent> timeline =
                auditService.findTimeline(
                        shipmentEvent.shipmentId()
                );

        assertEquals(1, timeline.size());
        assertEquals(result, timeline.get(0));
    }

    @Test
    void noDebeDuplicarEventoRepetido() {

        AuditEvent primero =
                auditService.record(shipmentEvent);

        AuditEvent segundo =
                auditService.record(shipmentEvent);

        assertEquals(primero, segundo);

        List<AuditEvent> timeline =
                auditService.findTimeline(
                        shipmentEvent.shipmentId()
                );

        assertEquals(1, timeline.size());
    }

    @Test
    void noDebeSobrescribirRegistroOriginal() {

        AuditEvent original =
                auditService.record(shipmentEvent);

        ShipmentEvent repetido = new ShipmentEvent(
                shipmentEvent.type(),
                shipmentEvent.eventId(),
                shipmentEvent.timestamp().plusSeconds(60),
                shipmentEvent.traceId(),
                shipmentEvent.correlationId(),
                shipmentEvent.shipmentId(),
                shipmentEvent.productoId(),
                "ENTREGADO",
                "CANCELADO",
                shipmentEvent.shipmentCreatedAt(),
                UUID.randomUUID().toString(),
                shipmentEvent.source()
        );

        AuditEvent resultado =
                auditService.record(repetido);

        assertEquals(original, resultado);

        assertEquals(
                "ENTREGADO",
                resultado.estadoNuevo()
        );

        assertEquals(
                shipmentEvent.actorId(),
                resultado.actor()
        );

        assertEquals(
                shipmentEvent.timestamp(),
                resultado.timestamp()
        );

        assertEquals(
                1,
                auditService.findTimeline(
                        shipmentEvent.shipmentId()
                ).size()
        );
    }

    @Test
    void debeConservarEventosDiferentesDelMismoEnvio() {

        auditService.record(shipmentEvent);

        ShipmentEvent segundoEvento = new ShipmentEvent(
                shipmentEvent.type(),
                UUID.randomUUID(),
                shipmentEvent.timestamp().plusSeconds(60),
                shipmentEvent.traceId(),
                shipmentEvent.correlationId(),
                shipmentEvent.shipmentId(),
                shipmentEvent.productoId(),
                "ENTREGADO",
                "CANCELADO",
                shipmentEvent.shipmentCreatedAt(),
                shipmentEvent.actorId(),
                shipmentEvent.source()
        );

        auditService.record(segundoEvento);

        List<AuditEvent> timeline =
                auditService.findTimeline(
                        shipmentEvent.shipmentId()
                );

        assertEquals(2, timeline.size());

        assertNotEquals(
                timeline.get(0).eventId(),
                timeline.get(1).eventId()
        );
    }
}
