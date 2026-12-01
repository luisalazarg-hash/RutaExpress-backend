
package com.rutaexpress.ms_reportes.service;

import com.rutaexpress.ms_reportes.dto.ShipmentEvent;
import com.rutaexpress.ms_reportes.repository.ShipmentEventRepository;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShipmentEventProcessorServiceTest {

    private ShipmentEventRepository repository;
    private ShipmentEventProcessorService service;
    private ShipmentEvent event;

    @BeforeEach
    void setUp() {

        repository = mock(ShipmentEventRepository.class);

        service = new ShipmentEventProcessorService(
                repository
        );

        event = new ShipmentEvent(
                "shipment.created",
                UUID.randomUUID(),
                Instant.parse("2026-12-01T12:00:01Z"),
                "trace-001",
                "correlation-001",
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                "CREADO",
                Instant.parse("2026-12-01T12:00:00Z"),
                "actor-001",
                "ms-envios"
        );
    }

    private int insertar(
            ShipmentEventRepository target
    ) {

        return target.insertIfAbsent(
                event.eventId(),
                event.type(),
                event.timestamp(),
                event.traceId(),
                event.correlationId(),
                event.shipmentId(),
                event.productoId(),
                event.estadoAnterior(),
                event.estadoNuevo(),
                event.shipmentCreatedAt(),
                event.actorId(),
                event.source()
        );
    }

    @Test
    void debeInsertarEventoNuevo() {

        when(insertar(repository)).thenReturn(1);

        assertDoesNotThrow(
                () -> service.procesar(event)
        );

        insertar(verify(repository, times(1)));

        verifyNoMoreInteractions(repository);
    }

    @Test
    void debeAceptarEventoDuplicadoSinError() {

        when(insertar(repository)).thenReturn(1, 0);

        assertDoesNotThrow(
                () -> service.procesar(event)
        );

        assertDoesNotThrow(
                () -> service.procesar(event)
        );

        insertar(verify(repository, times(2)));

        verifyNoMoreInteractions(repository);
    }

    @Test
    void debePropagarErrorDePersistencia() {

        IllegalStateException error =
                new IllegalStateException(
                        "Error de conexion con PostgreSQL"
                );

        when(insertar(repository)).thenThrow(error);

        IllegalStateException resultado = assertThrows(
                IllegalStateException.class,
                () -> service.procesar(event)
        );

        assertSame(error, resultado);

        insertar(verify(repository, times(1)));

        verifyNoMoreInteractions(repository);
    }
}
