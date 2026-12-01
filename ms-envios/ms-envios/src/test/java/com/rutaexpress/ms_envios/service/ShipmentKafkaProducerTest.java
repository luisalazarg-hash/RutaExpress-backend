
package com.rutaexpress.ms_envios.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rutaexpress.ms_envios.dto.ShipmentEvent;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith({
        MockitoExtension.class,
        OutputCaptureExtension.class
})
class ShipmentKafkaProducerTest {

    private static final String TOPIC = "shipments.events";

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private ObjectMapper objectMapper;
    private ShipmentKafkaProducer producer;
    private ShipmentEvent event;

    @BeforeEach
    void configurar() {

        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(
                        SerializationFeature.WRITE_DATES_AS_TIMESTAMPS
                );

        producer = new ShipmentKafkaProducer(
                kafkaTemplate,
                objectMapper,
                TOPIC
        );

        UUID shipmentId = UUID.randomUUID();

        event = new ShipmentEvent(
                "shipment.created",
                UUID.randomUUID(),
                Instant.parse("2026-12-01T12:00:00Z"),
                "1234567890abcdef1234567890abcdef",
                shipmentId.toString(),
                shipmentId,
                UUID.randomUUID(),
                null,
                "CREADO",
                Instant.parse("2026-12-01T12:00:00Z"),
                UUID.randomUUID().toString(),
                "ms-envios"
        );
    }

    @Test
    void debePublicarEventoConClaveYJsonCorrectos(
            CapturedOutput output
    ) throws Exception {

        ProducerRecord<String, String> record =
                new ProducerRecord<>(
                        TOPIC,
                        event.shipmentId().toString(),
                        objectMapper.writeValueAsString(event)
                );

        RecordMetadata metadata = new RecordMetadata(
                new TopicPartition(TOPIC, 1),
                42L,
                0,
                -1L,
                -1,
                -1
        );

        SendResult<String, String> result =
                new SendResult<>(record, metadata);

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.shipmentId().toString()),
                anyString()
        )).thenReturn(
                CompletableFuture.completedFuture(result)
        );

        producer.publicar(event);

        ArgumentCaptor<String> payloadCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(kafkaTemplate).send(
                eq(TOPIC),
                eq(event.shipmentId().toString()),
                payloadCaptor.capture()
        );

        JsonNode json = objectMapper.readTree(
                payloadCaptor.getValue()
        );

        assertEquals(
                event.type(),
                json.get("type").asText()
        );

        assertEquals(
                event.eventId().toString(),
                json.get("eventId").asText()
        );

        assertEquals(
                event.shipmentId().toString(),
                json.get("shipmentId").asText()
        );

        assertEquals(
                event.actorId(),
                json.get("actorId").asText()
        );

        assertEquals(
                event.traceId(),
                json.get("traceId").asText()
        );

        assertEquals(
                event.correlationId(),
                json.get("correlationId").asText()
        );

        assertEquals(
                "CREADO",
                json.get("estadoNuevo").asText()
        );

        assertEquals(
                "ms-envios",
                json.get("source").asText()
        );

        ShipmentEvent deserializado =
                objectMapper.readValue(
                        payloadCaptor.getValue(),
                        ShipmentEvent.class
                );

        assertEquals(event, deserializado);

        assertTrue(
                output.getAll().contains(
                        "Evento Kafka publicado"
                )
        );
    }

    @Test
    void debeRegistrarErrorAsincronoDeKafka(
            CapturedOutput output
    ) {

        CompletableFuture<SendResult<String, String>> future =
                new CompletableFuture<>();

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.shipmentId().toString()),
                anyString()
        )).thenReturn(future);

        assertDoesNotThrow(
                () -> producer.publicar(event)
        );

        future.completeExceptionally(
                new RuntimeException("Kafka no disponible")
        );

        verify(kafkaTemplate).send(
                eq(TOPIC),
                eq(event.shipmentId().toString()),
                anyString()
        );

        assertTrue(
                output.getAll().contains(
                        "Error publicando evento Kafka"
                )
        );
    }

    @Test
    void debeControlarErrorSincronoDeKafka(
            CapturedOutput output
    ) {

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.shipmentId().toString()),
                anyString()
        )).thenThrow(
                new RuntimeException("Error de conexion")
        );

        assertDoesNotThrow(
                () -> producer.publicar(event)
        );

        verify(kafkaTemplate).send(
                eq(TOPIC),
                eq(event.shipmentId().toString()),
                anyString()
        );

        assertTrue(
                output.getAll().contains(
                        "Error enviando evento Kafka"
                )
        );
    }

    @Test
    void noDebePublicarSiFallaSerializacion(
            CapturedOutput output
    ) throws Exception {

        ObjectMapper mapperSimulado =
                mock(ObjectMapper.class);

        when(mapperSimulado.writeValueAsString(event))
                .thenThrow(
                        new JsonProcessingException(
                                "Error de serializacion"
                        ) {}
                );

        ShipmentKafkaProducer producerConError =
                new ShipmentKafkaProducer(
                        kafkaTemplate,
                        mapperSimulado,
                        TOPIC
                );

        assertDoesNotThrow(
                () -> producerConError.publicar(event)
        );

        verifyNoInteractions(kafkaTemplate);

        assertTrue(
                output.getAll().contains(
                        "Error serializando evento Kafka"
                )
        );
    }
}
