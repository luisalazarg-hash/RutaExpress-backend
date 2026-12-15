
package com.rutaexpress.ms_envios.service;

import com.rutaexpress.ms_envios.dto.ShipmentEvent;
import com.rutaexpress.ms_envios.model.Envio;
import com.rutaexpress.ms_envios.model.EstadoEnvio;
import com.rutaexpress.ms_envios.repository.EnvioRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnvioServiceTest {

    @Mock
    private EnvioRepository repository;

    @Mock
    private ShipmentEventPublisher eventPublisher;

    @Mock
    private ShipmentKafkaProducer kafkaProducer;

    private EnvioService service;
    private Envio envio;

    private UUID shipmentId;
    private UUID productoId;
    private String actorId;

    @BeforeEach
    void configurar() {

        service = new EnvioService(
                repository,
                eventPublisher,
                kafkaProducer
        );

        shipmentId = UUID.randomUUID();
        productoId = UUID.randomUUID();
        actorId = UUID.randomUUID().toString();

        envio = new Envio(
                productoId,
                "Destinatario de prueba",
                "Direccion origen",
                "Direccion destino"
        );

        envio.setEstado(EstadoEnvio.CREADO);

        ReflectionTestUtils.setField(
                envio,
                "id",
                shipmentId
        );

        ReflectionTestUtils.setField(
                envio,
                "creadoEn",
                Instant.parse("2026-12-01T12:00:00Z")
        );

        autenticarUsuario(true);
    }

    @AfterEach
    void limpiarContexto() {

        SecurityContextHolder.clearContext();

        RequestContextHolder.resetRequestAttributes();

        if (TransactionSynchronizationManager
                .isSynchronizationActive()) {

            TransactionSynchronizationManager
                    .clearSynchronization();
        }

        TransactionSynchronizationManager
                .setActualTransactionActive(false);
    }

    private void autenticarUsuario(boolean incluirOid) {

        Jwt.Builder builder = Jwt
                .withTokenValue("token-de-prueba")
                .header("alg", "RS256")
                .claim("sub", "usuario-de-prueba");

        if (incluirOid) {
            builder.claim("oid", actorId);
        }
        builder.claim("preferred_username", "usuario@rutaexpress.cl");

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(
                        builder.build(),
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_ADMIN"
                                )
                        )
                );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }

    private void iniciarTransaccionSimulada() {

        TransactionSynchronizationManager
                .setActualTransactionActive(true);

        TransactionSynchronizationManager
                .initSynchronization();
    }

    @Test
    void debeGenerarEventoAlCrearEnvio() {

        String traceId =
                "1234567890abcdef1234567890abcdef";

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.addHeader(
                "traceparent",
                "00-" + traceId + "-1234567890abcdef-01"
        );

        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(request)
        );

        when(repository.save(envio))
                .thenReturn(envio);

        Envio resultado = service.guardar(envio);

        ArgumentCaptor<ShipmentEvent> captor =
                ArgumentCaptor.forClass(ShipmentEvent.class);

        verify(kafkaProducer).publicar(captor.capture());

        ShipmentEvent event = captor.getValue();

        assertEquals(envio, resultado);
        assertEquals("shipment.created", event.type());
        assertEquals(shipmentId, event.shipmentId());
        assertEquals(productoId, event.productoId());
        assertEquals(actorId, event.actorId());
        assertEquals("usuario@rutaexpress.cl", event.actorName());
        assertEquals(traceId, event.traceId());

        assertEquals(
                shipmentId.toString(),
                event.correlationId()
        );

        assertNull(event.estadoAnterior());
        assertEquals("CREADO", event.estadoNuevo());
        assertEquals("ms-envios", event.source());

        assertEquals(
                envio.getCreadoEn(),
                event.shipmentCreatedAt()
        );

        assertNotNull(event.eventId());
        assertNotNull(event.timestamp());

        verify(eventPublisher).pedidoCreado(envio);
    }

    @Test
    void debePublicarCambioDeEstadoDespuesDelCommit() {

        when(repository.findById(shipmentId))
                .thenReturn(java.util.Optional.of(envio));

        when(repository.save(envio))
                .thenReturn(envio);

        iniciarTransaccionSimulada();

        service.cambiarEstado(
                shipmentId,
                EstadoEnvio.EN_RUTA
        );

        // Kafka no debe recibir el evento antes del commit.
        verifyNoInteractions(kafkaProducer);

        List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager
                        .getSynchronizations();

        assertEquals(1, synchronizations.size());

        // Simulamos la confirmacion de la transaccion.
        synchronizations.forEach(
                TransactionSynchronization::afterCommit
        );

        ArgumentCaptor<ShipmentEvent> captor =
                ArgumentCaptor.forClass(ShipmentEvent.class);

        verify(kafkaProducer).publicar(captor.capture());

        ShipmentEvent event = captor.getValue();

        assertEquals(
                "shipment.status.changed",
                event.type()
        );

        assertEquals(shipmentId, event.shipmentId());
        assertEquals("CREADO", event.estadoAnterior());
        assertEquals("EN_RUTA", event.estadoNuevo());
        assertEquals(actorId, event.actorId());

        assertEquals(
                shipmentId.toString(),
                event.correlationId()
        );

        assertTrue(
                event.traceId().matches("[0-9a-f]{32}")
        );

        verify(eventPublisher).estadoModificado(
                envio,
                EstadoEnvio.CREADO
        );
    }

    @Test
    void noDebePublicarSiElEstadoNoCambia() {

        when(repository.findById(shipmentId))
                .thenReturn(java.util.Optional.of(envio));

        when(repository.save(envio))
                .thenReturn(envio);

        service.cambiarEstado(
                shipmentId,
                EstadoEnvio.CREADO
        );

        verifyNoInteractions(kafkaProducer);
    }

    @Test
    void noDebePublicarSiLaTransaccionSeRevierte() {

        when(repository.findById(shipmentId))
                .thenReturn(java.util.Optional.of(envio));

        when(repository.save(envio))
                .thenReturn(envio);

        iniciarTransaccionSimulada();

        service.cambiarEstado(
                shipmentId,
                EstadoEnvio.EN_RUTA
        );

        List<TransactionSynchronization> synchronizations =
                TransactionSynchronizationManager
                        .getSynchronizations();

        assertEquals(1, synchronizations.size());

        // Simulamos un rollback sin ejecutar afterCommit.
        synchronizations.forEach(sync ->
                sync.afterCompletion(
                        TransactionSynchronization
                                .STATUS_ROLLED_BACK
                )
        );

        verifyNoInteractions(kafkaProducer);
    }

    @Test
    void debeRechazarUsuarioSinOid() {

        autenticarUsuario(false);

        assertThrows(
                AccessDeniedException.class,
                () -> service.guardar(envio)
        );

        assertThrows(
                AccessDeniedException.class,
                () -> service.cambiarEstado(
                        shipmentId,
                        EstadoEnvio.EN_RUTA
                )
        );

        verifyNoInteractions(
                repository,
                eventPublisher,
                kafkaProducer
        );
    }

    @Test
    void debeRechazarUsuarioNoAutenticado() {

        SecurityContextHolder.clearContext();

        assertThrows(
                AccessDeniedException.class,
                () -> service.guardar(envio)
        );

        verifyNoInteractions(
                repository,
                eventPublisher,
                kafkaProducer
        );
    }

    @Test
    void noDebePublicarSiFallaElGuardado() {

        when(repository.save(envio))
                .thenThrow(
                        new RuntimeException(
                                "Error guardando en PostgreSQL"
                        )
                );

        assertThrows(
                RuntimeException.class,
                () -> service.guardar(envio)
        );

        verifyNoInteractions(
                eventPublisher,
                kafkaProducer
        );
    }
}
