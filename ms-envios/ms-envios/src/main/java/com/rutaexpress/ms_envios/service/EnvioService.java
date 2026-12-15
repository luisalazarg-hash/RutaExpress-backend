
package com.rutaexpress.ms_envios.service;

import com.rutaexpress.ms_envios.dto.ShipmentEvent;
import com.rutaexpress.ms_envios.model.Envio;
import com.rutaexpress.ms_envios.model.EstadoEnvio;
import com.rutaexpress.ms_envios.repository.EnvioRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class EnvioService {

    private static final Pattern TRACEPARENT_PATTERN =
            Pattern.compile(
                    "^00-([0-9a-f]{32})-([0-9a-f]{16})-[0-9a-f]{2}$"
            );

    private final EnvioRepository repository;
    private final ShipmentEventPublisher eventPublisher;
    private final ShipmentKafkaProducer kafkaProducer;

    public EnvioService(
            EnvioRepository repository,
            ShipmentEventPublisher eventPublisher,
            ShipmentKafkaProducer kafkaProducer) {

        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.kafkaProducer = kafkaProducer;
    }

    public Envio guardar(Envio envio) {

        String actorId = obtenerActorId();
        String actorName = obtenerActorName(actorId);
        String traceId = obtenerTraceId();

        Envio guardado = repository.save(envio);

        publicarDespuesDeCommit(
                crearEvento(
                        "shipment.created",
                        guardado,
                        null,
                        actorId,
                        actorName,
                        traceId
                )
        );

        eventPublisher.pedidoCreado(guardado);

        return guardado;
    }

    public List<Envio> listar() {
        return repository.findAll();
    }

    public List<Envio> listarPorEstado(EstadoEnvio estado) {
        return repository.findByEstado(estado);
    }

    public Envio obtener(UUID id) {
        return repository.findById(id).orElseThrow();
    }

    public Envio actualizarDetalles(
            UUID id,
            UUID productoId,
            String destinatario,
            String direccionOrigen,
            String direccionDestino) {

        Envio envio = obtener(id);

        envio.setProductoId(productoId);
        envio.setDestinatario(destinatario);
        envio.setDireccionOrigen(direccionOrigen);
        envio.setDireccionDestino(direccionDestino);

        return repository.save(envio);
    }

    @Transactional
    public Envio cambiarEstado(UUID id, EstadoEnvio estado) {

        String actorId = obtenerActorId();
        String actorName = obtenerActorName(actorId);
        String traceId = obtenerTraceId();

        Envio envio = obtener(id);

        EstadoEnvio estadoAnterior = envio.getEstado();

        envio.setEstado(estado);

        Envio actualizado = repository.save(envio);

        if (estadoAnterior != estado) {

            publicarDespuesDeCommit(
                    crearEvento(
                            "shipment.status.changed",
                            actualizado,
                            estadoAnterior,
                            actorId,
                            actorName,
                            traceId
                    )
            );
        }

        eventPublisher.estadoModificado(
                actualizado,
                estadoAnterior
        );

        return actualizado;
    }

    public void eliminar(UUID id) {
        repository.deleteById(id);
    }

    private ShipmentEvent crearEvento(
            String type,
            Envio envio,
            EstadoEnvio estadoAnterior,
            String actorId,
            String actorName,
            String traceId) {

        return new ShipmentEvent(
                type,
                UUID.randomUUID(),
                Instant.now(),
                traceId,
                envio.getId().toString(),
                envio.getId(),
                envio.getProductoId(),
                estadoAnterior == null
                        ? null
                        : estadoAnterior.name(),
                envio.getEstado().name(),
                envio.getCreadoEn(),
                actorId,
                "ms-envios",
                actorName
        );
    }

    private String obtenerActorId() {

        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication instanceof JwtAuthenticationToken jwt
                && jwt.isAuthenticated()) {

            String oid = jwt.getToken()
                    .getClaimAsString("oid");

            if (oid != null && !oid.isBlank()) {
                return oid;
            }
        }

        throw new AccessDeniedException(
                "No se pudo identificar al usuario autenticado"
        );
    }

    private String obtenerActorName(String actorId) {
        Authentication authentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (authentication instanceof JwtAuthenticationToken jwt
                && jwt.isAuthenticated()) {
            String name = jwt.getToken().getClaimAsString("name");
            if (name != null && !name.isBlank()) {
                return name;
            }

            String username = jwt.getToken().getClaimAsString("preferred_username");
            if (username != null && !username.isBlank()) {
                return username;
            }
        }

        return actorId;
    }

    private String obtenerTraceId() {

        if (RequestContextHolder.getRequestAttributes()
                instanceof ServletRequestAttributes attributes) {

            String traceparent = attributes.getRequest()
                    .getHeader("traceparent");

            if (traceparent != null) {

                Matcher matcher =
                        TRACEPARENT_PATTERN.matcher(traceparent);

                if (matcher.matches()
                        && !matcher.group(1).equals(
                                "00000000000000000000000000000000")
                        && !matcher.group(2).equals(
                                "0000000000000000")) {

                    return matcher.group(1);
                }
            }
        }

        return UUID.randomUUID()
                .toString()
                .replace("-", "");
    }

    private void publicarDespuesDeCommit(ShipmentEvent event) {

        if (TransactionSynchronizationManager
                    .isActualTransactionActive()
                && TransactionSynchronizationManager
                    .isSynchronizationActive()) {

            TransactionSynchronizationManager
                    .registerSynchronization(
                            new TransactionSynchronization() {

                                @Override
                                public void afterCommit() {
                                    kafkaProducer.publicar(event);
                                }
                            }
                    );

        } else {
            kafkaProducer.publicar(event);
        }
    }
}
