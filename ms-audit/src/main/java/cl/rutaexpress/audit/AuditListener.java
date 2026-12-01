
package cl.rutaexpress.audit;

import cl.rutaexpress.audit.dto.ShipmentEvent;
import cl.rutaexpress.audit.dto.AuditTimelineEvent;
import cl.rutaexpress.audit.model.AuditEvent;
import cl.rutaexpress.audit.service.AuditService;
import cl.rutaexpress.audit.service.AuditKafkaProducer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class AuditListener {

    private static final Logger log =
            LoggerFactory.getLogger(AuditListener.class);

    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final AuditKafkaProducer auditKafkaProducer;

    public AuditListener(
            AuditService auditService,
            ObjectMapper objectMapper,
            AuditKafkaProducer auditKafkaProducer
    ) {
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.auditKafkaProducer = auditKafkaProducer;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.shipments:shipments.events}",
            groupId = "rutaexpress-audit"
    )
    public void consume(String message) {

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException(
                    "El mensaje Kafka esta vacio"
            );
        }

        ShipmentEvent event;

        try {

            JsonNode json = objectMapper.readTree(message);

            if (json == null || !json.isObject()) {
                throw new IllegalArgumentException(
                        "El mensaje Kafka no es un objeto JSON"
                );
            }

            // Ignorar mensajes de pruebas manuales.
            if (json.path("test").isBoolean()
                    && json.path("test").booleanValue()) {

                log.info(
                        "Mensaje de prueba Kafka ignorado"
                );

                return;
            }

            event = objectMapper.treeToValue(
                    json,
                    ShipmentEvent.class
            );

        } catch (JsonProcessingException exception) {

            throw new IllegalArgumentException(
                    "No se pudo deserializar el evento Kafka",
                    exception
            );
        }

        validarEvento(event);

        log.info(
                "Evento Kafka recibido. eventId={}, type={}, shipmentId={}, traceId={}",
                event.eventId(),
                event.type(),
                event.shipmentId(),
                event.traceId()
        );

        // Guardar el evento en PostgreSQL.
        AuditEvent auditEvent = auditService.record(event);

        log.info(
                "Evento de auditoria almacenado. eventId={}, shipmentId={}",
                auditEvent.eventId(),
                auditEvent.shipmentId()
        );

        // Construir el evento para audit.timeline.
        AuditTimelineEvent timelineEvent =
                crearTimelineEvent(auditEvent);

        // Publicar despues de confirmar la persistencia.
        auditKafkaProducer.publicar(timelineEvent);

        log.info(
                "Procesamiento de auditoria completado. eventId={}, traceId={}",
                auditEvent.eventId(),
                auditEvent.traceId()
        );
    }

    private AuditTimelineEvent crearTimelineEvent(
            AuditEvent event
    ) {

        return new AuditTimelineEvent(
                event.type(),
                event.eventId(),
                event.timestamp(),
                event.traceId(),
                event.correlationId(),
                event.shipmentId(),
                event.actor(),
                event.source(),
                event.estadoAnterior(),
                event.estadoNuevo()
        );
    }

    private void validarEvento(ShipmentEvent event) {

        if (event == null
                || event.eventId() == null
                || event.shipmentId() == null
                || event.timestamp() == null
                || estaVacio(event.type())
                || estaVacio(event.actorId())
                || estaVacio(event.source())
                || estaVacio(event.traceId())
                || estaVacio(event.correlationId())) {

            throw new IllegalArgumentException(
                    "El evento Kafka no contiene los campos obligatorios"
            );
        }

        if (!"shipment.created".equals(event.type())
                && !"shipment.status.changed".equals(event.type())) {

            throw new IllegalArgumentException(
                    "Tipo de evento Kafka no soportado: "
                            + event.type()
            );
        }
    }

    private boolean estaVacio(String value) {
        return value == null || value.isBlank();
    }
}
