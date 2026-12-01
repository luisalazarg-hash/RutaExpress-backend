
package com.rutaexpress.ms_reportes.kafka;

import com.rutaexpress.ms_reportes.dto.ShipmentEvent;
import com.rutaexpress.ms_reportes.service.ShipmentEventProcessor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Component;

import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.kafka.annotation.KafkaListener;

@Component
public class ReporteKafkaListener {

    private static final Logger log =
            LoggerFactory.getLogger(ReporteKafkaListener.class);

    private static final Set<String> ESTADOS_VALIDOS = Set.of(
            "CREADO",
            "EN_PREPARACION",
            "EN_RUTA",
            "ENTREGADO",
            "CANCELADO"
    );

    private final ShipmentEventProcessor processor;
    private final ObjectMapper objectMapper;

    public ReporteKafkaListener(
            ShipmentEventProcessor processor,
            ObjectMapper objectMapper
    ) {
        this.processor = processor;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.shipments:shipments.events}",
            groupId = "rutaexpress-reports"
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

            if (json.path("test").isBoolean()
                    && json.path("test").booleanValue()) {

                log.info("Mensaje de prueba Kafka ignorado");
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

        processor.procesar(event);

        log.info(
                "Evento de reporteria procesado. eventId={}, shipmentId={}",
                event.eventId(),
                event.shipmentId()
        );
    }

    private void validarEvento(ShipmentEvent event) {

        if (event == null
                || event.eventId() == null
                || event.shipmentId() == null
                || event.timestamp() == null
                || event.shipmentCreatedAt() == null
                || estaVacio(event.type())
                || estaVacio(event.traceId())
                || estaVacio(event.correlationId())
                || estaVacio(event.actorId())
                || estaVacio(event.source())
                || estaVacio(event.estadoNuevo())) {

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

        if (!ESTADOS_VALIDOS.contains(event.estadoNuevo())) {

            throw new IllegalArgumentException(
                    "Estado nuevo no valido: "
                            + event.estadoNuevo()
            );
        }

        if (event.timestamp().isBefore(event.shipmentCreatedAt())) {

            throw new IllegalArgumentException(
                    "La fecha del evento es anterior a la creacion del envio"
            );
        }

        if ("shipment.created".equals(event.type())) {

            if (!"CREADO".equals(event.estadoNuevo())
                    || event.estadoAnterior() != null) {

                throw new IllegalArgumentException(
                        "Evento de creacion inconsistente"
                );
            }
        }

        if ("shipment.status.changed".equals(event.type())) {

            if (estaVacio(event.estadoAnterior())
                    || !ESTADOS_VALIDOS.contains(event.estadoAnterior())
                    || event.estadoAnterior().equals(event.estadoNuevo())) {

                throw new IllegalArgumentException(
                        "Cambio de estado inconsistente"
                );
            }
        }
    }

    private boolean estaVacio(String value) {

        return value == null || value.isBlank();
    }
}
