package com.rutaexpress.ms_notificaciones.service;

import com.rabbitmq.client.Channel;
import com.rutaexpress.ms_notificaciones.dto.NotificacionEvento;
import com.rutaexpress.ms_notificaciones.model.CanalNotificacion;
import com.rutaexpress.ms_notificaciones.model.Notificacion;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;

@Service
public class NotificacionConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificacionConsumer.class);
    private final NotificacionService notificacionService;

    public NotificacionConsumer(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @RabbitListener(queues = "${app.rabbitmq.queues.email}")
    public void procesarEmail(NotificacionEvento evento, Channel channel,
                              @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        procesar(evento, channel, tag, "email");
    }

    @RabbitListener(queues = "${app.rabbitmq.queues.warehouse}")
    public void procesarWarehouse(NotificacionEvento evento, Channel channel,
                                  @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        procesar(evento, channel, tag, "warehouse");
    }

    @RabbitListener(queues = "${app.rabbitmq.queues.label}")
    public void procesarLabel(NotificacionEvento evento, Channel channel,
                              @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        procesar(evento, channel, tag, "label");
    }

    private void procesar(NotificacionEvento evento, Channel channel, long deliveryTag, String flujo) throws IOException {
        // 1. Validación estricta: si el mensaje es inválido, rechazar directo a DLQ (sin ACK y sin reintentos)
        if (!esEventoValido(evento)) {
            log.warn("Mensaje inválido recibido en flujo {}. Rechazando hacia DLQ sin requeue.", flujo);
            channel.basicReject(deliveryTag, false);
            return;
        }

        // 2. Idempotencia persistida: si ya se procesó, confirmar con ACK
        if (evento.getEventId() != null && notificacionService.existeEvento(evento.getEventId())) {
            log.info("Evento RabbitMQ duplicado {}; se confirma con ACK", evento.getEventId());
            channel.basicAck(deliveryTag, false);
            return;
        }

        try {
            CanalNotificacion canal = resolverCanal(evento.getCanal());
            String mensaje = (evento.getMensaje() == null || evento.getMensaje().isBlank())
                    ? "Pedido " + evento.getEnvioId() + " - " + flujo
                    : evento.getMensaje();

            Notificacion notificacion = new Notificacion(
                    evento.getEnvioId(),
                    evento.getDestinatario(),
                    mensaje,
                    canal
            );
            notificacion.setEventId(evento.getEventId());
            notificacion.setEnviada(true);

            notificacionService.guardar(notificacion);
            channel.basicAck(deliveryTag, false);
            log.info("Comando {} procesado correctamente: envío {}, evento {}, canal {}",
                    flujo, evento.getEnvioId(), evento.getEventId(), canal);

        } catch (Exception exception) {
            // 3. Error transitorio (ej. fallo de BD o red): relanzar excepción para que Spring Retry
            // reintente (max-attempts: 3) y, al agotar los intentos, el recoverer lo envíe a la DLQ.
            log.error("Error transitorio procesando flujo {} (evento {}). Reintentando antes de DLQ...",
                    flujo, evento.getEventId(), exception);
            throw exception;
        }
    }

    private boolean esEventoValido(NotificacionEvento evento) {
        if (evento == null || evento.getEnvioId() == null) {
            return false;
        }
        if (evento.getEventId() == null || evento.getEventId().isBlank()) {
            return false;
        }
        return evento.getDestinatario() != null && !evento.getDestinatario().isBlank();
    }

    private CanalNotificacion resolverCanal(String canal) {
        if (canal == null || canal.isBlank()) {
            return CanalNotificacion.EMAIL;
        }
        return switch (canal.trim().toUpperCase()) {
            case "EMAIL" -> CanalNotificacion.EMAIL;
            case "SMS" -> CanalNotificacion.SMS;
            case "PUSH", "PUSH_NOTIFICATION", "NOTIFICATION" -> CanalNotificacion.PUSH;
            default -> CanalNotificacion.EMAIL;
        };
    }
}