
package cl.rutaexpress.audit.service;

import cl.rutaexpress.audit.dto.AuditTimelineEvent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

@Service
public class AuditKafkaProducer {

    private static final Logger log =
            LoggerFactory.getLogger(AuditKafkaProducer.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;

    public AuditKafkaProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${app.kafka.topics.audit-timeline:audit.timeline}")
            String topic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    public void publicar(AuditTimelineEvent event) {

        try {

            String key = event.eventId().toString();

            String payload =
                    objectMapper.writeValueAsString(event);

            SendResult<String, String> result =
                    kafkaTemplate.send(topic, key, payload)
                            .get(35, TimeUnit.SECONDS);

            log.info(
                    "Evento de auditoria publicado. eventId={}, shipmentId={}, topic={}, partition={}, offset={}",
                    event.eventId(),
                    event.shipmentId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset()
            );

        } catch (JsonProcessingException exception) {

            throw new IllegalStateException(
                    "Error serializando evento de auditoria: "
                            + event.eventId(),
                    exception
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Publicacion de auditoria interrumpida: "
                            + event.eventId(),
                    exception
            );

        } catch (ExecutionException | TimeoutException exception) {

            throw new IllegalStateException(
                    "No se pudo confirmar la publicacion del evento de auditoria: "
                            + event.eventId(),
                    exception
            );
        }
    }
}
