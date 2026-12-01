package com.rutaexpress.ms_envios.service;

import com.rutaexpress.ms_envios.dto.ShipmentNotificationEvent;
import com.rutaexpress.ms_envios.model.Envio;
import com.rutaexpress.ms_envios.model.EstadoEnvio;
import java.time.Instant;
import java.util.UUID;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ShipmentEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String topicExchange;
    private final String directExchange;
    private final String emailRoutingKey;
    private final String warehouseRoutingKey;
    private final String labelRoutingKey;

    public ShipmentEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.topic-exchange:cmd.topic}") String topicExchange,
            @Value("${app.rabbitmq.direct-exchange:cmd.direct}") String directExchange,
            @Value("${app.rabbitmq.routing-key.email:email.send}") String emailRoutingKey,
            @Value("${app.rabbitmq.routing-key.warehouse:warehouse.ticket}") String warehouseRoutingKey,
            @Value("${app.rabbitmq.routing-key.label:label.gen}") String labelRoutingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.topicExchange = topicExchange;
        this.directExchange = directExchange;
        this.emailRoutingKey = emailRoutingKey;
        this.warehouseRoutingKey = warehouseRoutingKey;
        this.labelRoutingKey = labelRoutingKey;
    }

    public void pedidoCreado(Envio envio) {
        // 1. Notificación por correo al cliente (Direct -> email.send -> q.cmd.email)
        publicar(directExchange, emailRoutingKey, envio, "email.send", detalleCreado(envio), "EMAIL", null);

        // 2. Ticket inicial de bodega/picking (Topic -> warehouse.ticket -> q.cmd.warehouse)
        publicar(topicExchange, warehouseRoutingKey, envio, "warehouse.ticket", detalleWarehouse(envio), "PUSH", null);

        // 3. Generación de etiqueta/guía (Direct -> label.gen -> q.cmd.label)
        publicar(directExchange, labelRoutingKey, envio, "label.gen", detalleEtiqueta(envio), "EMAIL", null);
    }

    public void estadoModificado(Envio envio, EstadoEnvio estadoAnterior) {
        // 1. Notificación de actualización al cliente (Topic -> email.status -> q.cmd.email)
        publicar(topicExchange, "email.status", envio, "email.status",
                detalleEstado(envio, estadoAnterior), "EMAIL", estadoAnterior);

        // 2. Flujo de warehouse: emitir ticket de picking/despacho en bodega (Direct -> warehouse.ticket -> q.cmd.warehouse)
        publicar(directExchange, warehouseRoutingKey, envio, "warehouse.ticket",
                detalleWarehouse(envio), "PUSH", estadoAnterior);
    }

    private void publicar(String targetExchange, String routingKey, Envio envio, String eventType,
                          String mensaje, String canal, EstadoEnvio estadoAnterior) {
        Instant now = Instant.now();
        UUID correlationId = UUID.randomUUID();
        rabbitTemplate.convertAndSend(targetExchange, routingKey, new ShipmentNotificationEvent(
                eventType,
                UUID.randomUUID(),
                now,
                correlationId.toString(),
                envio.getId().toString(),
                eventType,
                envio.getId(),
                envio.getProductoId(),
                envio.getDestinatario(),
                envio.getDireccionOrigen(),
                envio.getDireccionDestino(),
                mensaje,
                canal,
                estadoAnterior == null ? null : estadoAnterior.name(),
                envio.getEstado().name(),
                now));
    }

    private String detalleCreado(Envio envio) {
        return "Pedido " + envio.getId() + " creado. Destinatario: " + envio.getDestinatario()
                + ". Producto: " + envio.getProductoId() + ". Origen: " + envio.getDireccionOrigen()
                + ". Destino: " + envio.getDireccionDestino() + ". Estado: " + envio.getEstado() + ".";
    }

    private String detalleWarehouse(Envio envio) {
        return "Ticket Bodega (Picking) - Envío " + envio.getId() + ". Producto: " + envio.getProductoId()
                + ". Origen: " + envio.getDireccionOrigen() + ". Estado actual: " + envio.getEstado() + ".";
    }

    private String detalleEtiqueta(Envio envio) {
        return "Etiqueta/Guía de despacho generada para Envío " + envio.getId()
                + ". Destinatario: " + envio.getDestinatario() + ". Destino: " + envio.getDireccionDestino() + ".";
    }

    private String detalleEstado(Envio envio, EstadoEnvio anterior) {
        return "Pedido " + envio.getId() + " actualizado de " + anterior + " a " + envio.getEstado()
                + ". Destinatario: " + envio.getDestinatario() + ". Producto: " + envio.getProductoId()
                + ". Origen: " + envio.getDireccionOrigen() + ". Destino: " + envio.getDireccionDestino() + ".";
    }
}