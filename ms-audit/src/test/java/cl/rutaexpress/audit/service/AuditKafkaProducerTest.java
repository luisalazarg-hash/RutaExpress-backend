
package cl.rutaexpress.audit.service;

import cl.rutaexpress.audit.dto.AuditTimelineEvent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.TopicPartition;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditKafkaProducerTest {

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Mock
    private CompletableFuture<SendResult<String, String>> pending;

    private ObjectMapper objectMapper;
    private AuditKafkaProducer producer;
    private AuditTimelineEvent event;

    private static final String TOPIC = "audit.timeline";

    @BeforeEach
    void setUp() {

        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(
                        SerializationFeature.WRITE_DATES_AS_TIMESTAMPS
                );

        producer = new AuditKafkaProducer(
                kafkaTemplate,
                objectMapper,
                TOPIC
        );

        UUID shipmentId = UUID.randomUUID();

        event = new AuditTimelineEvent(
                "shipment.status.changed",
                UUID.randomUUID(),
                Instant.parse("2026-12-01T19:00:00Z"),
                "4bf92f3577b34da6a3ce929d0e0e4736",
                shipmentId.toString(),
                shipmentId,
                UUID.randomUUID().toString(),
                "ms-envios",
                "EN_RUTA",
                "ENTREGADO"
        );
    }

    @Test
    void debePublicarConTopicClaveYContenidoCorrectos()
            throws Exception {

        ProducerRecord<String, String> record =
                new ProducerRecord<>(
                        TOPIC,
                        event.eventId().toString(),
                        objectMapper.writeValueAsString(event)
                );

        RecordMetadata metadata = new RecordMetadata(
                new TopicPartition(TOPIC, 0),
                10L,
                0,
                System.currentTimeMillis(),
                36,
                200
        );

        SendResult<String, String> result =
                new SendResult<>(record, metadata);

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.eventId().toString()),
                anyString()
        )).thenReturn(
                CompletableFuture.completedFuture(result)
        );

        producer.publicar(event);

        ArgumentCaptor<String> payloadCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(kafkaTemplate).send(
                eq(TOPIC),
                eq(event.eventId().toString()),
                payloadCaptor.capture()
        );

        AuditTimelineEvent publicado =
                objectMapper.readValue(
                        payloadCaptor.getValue(),
                        AuditTimelineEvent.class
                );

        assertEquals(event, publicado);
    }

    @Test
    void debePropagarErrorAsincronoDeKafka() {

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.eventId().toString()),
                anyString()
        )).thenReturn(
                CompletableFuture.failedFuture(
                        new IllegalStateException(
                                "Broker no disponible"
                        )
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> producer.publicar(event)
        );
    }

    @Test
    void debePropagarErrorSincronoDeKafka() {

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.eventId().toString()),
                anyString()
        )).thenThrow(
                new IllegalStateException(
                        "No se pudo enviar el mensaje"
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> producer.publicar(event)
        );
    }

    @Test
    void noDebeEnviarSiFallaSerializacion()
            throws Exception {

        ObjectMapper mapper = mock(ObjectMapper.class);

        when(mapper.writeValueAsString(event))
                .thenThrow(
                        new JsonProcessingException(
                                "Error de serializacion"
                        ) {}
                );

        AuditKafkaProducer producerConError =
                new AuditKafkaProducer(
                        kafkaTemplate,
                        mapper,
                        TOPIC
                );

        assertThrows(
                IllegalStateException.class,
                () -> producerConError.publicar(event)
        );

        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void debePropagarErrorPorTiempoDeEspera()
            throws Exception {

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.eventId().toString()),
                anyString()
        )).thenReturn(pending);

        when(pending.get(35, TimeUnit.SECONDS))
                .thenThrow(
                        new TimeoutException(
                                "Tiempo de espera agotado"
                        )
                );

        assertThrows(
                IllegalStateException.class,
                () -> producer.publicar(event)
        );
    }

    @Test
    void debeRestaurarInterrupcionDelHilo()
            throws Exception {

        when(kafkaTemplate.send(
                eq(TOPIC),
                eq(event.eventId().toString()),
                anyString()
        )).thenReturn(pending);

        when(pending.get(35, TimeUnit.SECONDS))
                .thenThrow(new InterruptedException());

        try {

            assertThrows(
                    IllegalStateException.class,
                    () -> producer.publicar(event)
            );

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

        } finally {

            Thread.interrupted();
        }
    }
}
