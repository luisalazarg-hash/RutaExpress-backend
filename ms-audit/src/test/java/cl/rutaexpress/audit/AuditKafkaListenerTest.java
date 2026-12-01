
package cl.rutaexpress.audit;

import cl.rutaexpress.audit.dto.ShipmentEvent;
import cl.rutaexpress.audit.dto.AuditTimelineEvent;
import cl.rutaexpress.audit.model.AuditEvent;
import cl.rutaexpress.audit.service.AuditService;
import cl.rutaexpress.audit.service.AuditKafkaProducer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditKafkaListenerTest {

    @Mock
    private AuditService auditService;

    @Mock
    private AuditKafkaProducer auditKafkaProducer;

    private ObjectMapper objectMapper;
    private AuditListener listener;

    private ShipmentEvent shipmentEvent;
    private AuditEvent auditEvent;
    private AuditTimelineEvent timelineEvent;

    @BeforeEach
    void setUp() {

        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(
                        SerializationFeature.WRITE_DATES_AS_TIMESTAMPS
                );

        listener = new AuditListener(
                auditService,
                objectMapper,
                auditKafkaProducer
        );

        UUID eventId = UUID.randomUUID();
        UUID shipmentId = UUID.randomUUID();

        Instant timestamp = Instant.parse(
                "2026-12-01T19:00:00Z"
        );

        shipmentEvent = new ShipmentEvent(
                "shipment.status.changed",
                eventId,
                timestamp,
                "4bf92f3577b34da6a3ce929d0e0e4736",
                shipmentId.toString(),
                shipmentId,
                UUID.randomUUID(),
                "EN_RUTA",
                "ENTREGADO",
                timestamp.minusSeconds(3600),
                UUID.randomUUID().toString(),
                "ms-envios"
        );

        auditEvent = new AuditEvent(
                shipmentEvent.eventId(),
                shipmentEvent.shipmentId(),
                shipmentEvent.type(),
                shipmentEvent.actorId(),
                shipmentEvent.timestamp(),
                shipmentEvent.source(),
                shipmentEvent.traceId(),
                shipmentEvent.correlationId(),
                shipmentEvent.estadoAnterior(),
                shipmentEvent.estadoNuevo()
        );

        timelineEvent = new AuditTimelineEvent(
                auditEvent.type(),
                auditEvent.eventId(),
                auditEvent.timestamp(),
                auditEvent.traceId(),
                auditEvent.correlationId(),
                auditEvent.shipmentId(),
                auditEvent.actor(),
                auditEvent.source(),
                auditEvent.estadoAnterior(),
                auditEvent.estadoNuevo()
        );
    }

    @Test
    void debeGuardarYPublicarEventoValido() throws Exception {

        when(auditService.record(shipmentEvent))
                .thenReturn(auditEvent);

        String message =
                objectMapper.writeValueAsString(shipmentEvent);

        listener.consume(message);

        InOrder orden = inOrder(
                auditService,
                auditKafkaProducer
        );

        orden.verify(auditService)
                .record(shipmentEvent);

        orden.verify(auditKafkaProducer)
                .publicar(timelineEvent);

        orden.verifyNoMoreInteractions();
    }

    @Test
    void debeIgnorarMensajesDePrueba() {

        listener.consume("""
                {
                    "test": true,
                    "eventId": "TEST-001"
                }
                """);

        verifyNoInteractions(
                auditService,
                auditKafkaProducer
        );
    }

    @Test
    void debeRechazarJsonIncorrecto() {

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume("{json-invalido")
        );

        verifyNoInteractions(
                auditService,
                auditKafkaProducer
        );
    }

    @Test
    void debeRechazarMensajeVacio() {

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume("")
        );

        verifyNoInteractions(
                auditService,
                auditKafkaProducer
        );
    }

    @Test
    void debeRechazarEventoSinCamposObligatorios()
            throws Exception {

        ObjectNode json =
                objectMapper.valueToTree(shipmentEvent);

        json.remove("eventId");

        String message =
                objectMapper.writeValueAsString(json);

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(message)
        );

        verifyNoInteractions(
                auditService,
                auditKafkaProducer
        );
    }

    @Test
    void debeRechazarTipoDeEventoNoSoportado()
            throws Exception {

        ObjectNode json =
                objectMapper.valueToTree(shipmentEvent);

        json.put("type", "shipment.unknown");

        String message =
                objectMapper.writeValueAsString(json);

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(message)
        );

        verifyNoInteractions(
                auditService,
                auditKafkaProducer
        );
    }

    @Test
    void noDebePublicarSiFallaPersistencia()
            throws Exception {

        when(auditService.record(shipmentEvent))
                .thenThrow(
                        new IllegalStateException(
                                "PostgreSQL no disponible"
                        )
                );

        String message =
                objectMapper.writeValueAsString(shipmentEvent);

        assertThrows(
                IllegalStateException.class,
                () -> listener.consume(message)
        );

        verify(auditService).record(shipmentEvent);

        verifyNoInteractions(auditKafkaProducer);
    }

    @Test
    void debePermitirReprocesamientoSiFallaPublicacion()
            throws Exception {

        when(auditService.record(shipmentEvent))
                .thenReturn(auditEvent);

        doThrow(
                new IllegalStateException(
                        "Kafka no disponible"
                )
        )
                .doNothing()
                .when(auditKafkaProducer)
                .publicar(timelineEvent);

        String message =
                objectMapper.writeValueAsString(shipmentEvent);

        // Primera ejecucion: falla la publicacion.
        assertThrows(
                IllegalStateException.class,
                () -> listener.consume(message)
        );

        // Segunda ejecucion: publicacion exitosa.
        assertDoesNotThrow(
                () -> listener.consume(message)
        );

        verify(auditService, times(2))
                .record(shipmentEvent);

        verify(auditKafkaProducer, times(2))
                .publicar(timelineEvent);
    }
}
