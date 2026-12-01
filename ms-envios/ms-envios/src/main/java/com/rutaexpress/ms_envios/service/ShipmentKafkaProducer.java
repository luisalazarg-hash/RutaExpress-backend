package com.rutaexpress.ms_envios.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rutaexpress.ms_envios.dto.ShipmentEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class ShipmentKafkaProducer {

    private static final Logger log = LoggerFactory.getLogger(ShipmentKafkaProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;

    public ShipmentKafkaProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${app.kafka.topics.shipments:shipments.events}") String topic) {

        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    public void publicar(ShipmentEvent event) {

        try {
            String key = event.shipmentId().toString();
            String payload = objectMapper.writeValueAsString(event);

            kafkaTemplate.send(topic, key, payload)
                    .whenComplete((result, exception) -> {

                        if (exception != null) {
                            log.error(
                                    "Error publicando evento Kafka. eventId={}, shipmentId={}",
                                    event.eventId(),
                                    event.shipmentId(),
                                    exception);
                            return;
                        }

                        log.info(
                                "Evento Kafka publicado. eventId={}, type={}, topic={}, partition={}, offset={}",
                                event.eventId(),
                                event.type(),
                                result.getRecordMetadata().topic(),
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset());
                    });

        } catch (JsonProcessingException exception) {

            log.error(
                    "Error serializando evento Kafka. eventId={}",
                    event.eventId(),
                    exception);

        } catch (RuntimeException exception) {

            log.error(
                    "Error enviando evento Kafka. eventId={}",
                    event.eventId(),
                    exception);
        }
    }
}