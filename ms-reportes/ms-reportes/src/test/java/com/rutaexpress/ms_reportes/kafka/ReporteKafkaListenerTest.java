package com.rutaexpress.ms_reportes.kafka;

import com.rutaexpress.ms_reportes.dto.ShipmentEvent;
import com.rutaexpress.ms_reportes.service.ShipmentEventProcessor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReporteKafkaListenerTest {

    private ShipmentEventProcessor processor;
    private ObjectMapper objectMapper;
    private ReporteKafkaListener listener;

    private final Instant creadoEn =
            Instant.parse("2026-12-01T12:00:00Z");

    @BeforeEach
    void setUp() {

        processor = mock(ShipmentEventProcessor.class);

        objectMapper = new ObjectMapper()
                .findAndRegisterModules();

        listener = new ReporteKafkaListener(
                processor,
                objectMapper
        );
    }

    private ShipmentEvent crearEvento(
            String type,
            String estadoAnterior,
            String estadoNuevo
    ) {

        return new ShipmentEvent(
                type,
                UUID.randomUUID(),
                creadoEn.plusSeconds(3600),
                "trace-001",
                "correlation-001",
                UUID.randomUUID(),
                UUID.randomUUID(),
                estadoAnterior,
                estadoNuevo,
                creadoEn,
                "actor-001",
                "ms-envios"
        );
    }

    private ObjectNode crearJsonValido() {

        return objectMapper.valueToTree(
                crearEvento(
                        "shipment.created",
                        null,
                        "CREADO"
                )
        );
    }

    @Test
    void debeProcesarEventoDeCreacion() throws Exception {

        ShipmentEvent event = crearEvento(
                "shipment.created",
                null,
                "CREADO"
        );

        listener.consume(
                objectMapper.writeValueAsString(event)
        );

        verify(processor).procesar(event);
    }

    @Test
    void debeProcesarCambioDeEstado() throws Exception {

        ShipmentEvent event = crearEvento(
                "shipment.status.changed",
                "EN_PREPARACION",
                "EN_RUTA"
        );

        listener.consume(
                objectMapper.writeValueAsString(event)
        );

        verify(processor).procesar(event);
    }

    @Test
    void debeIgnorarMensajeDePrueba() {

        listener.consume("""
                {
                    "test": true,
                    "shipmentId": "ENV-001"
                }
                """);

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarMensajeVacio() {

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume("")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume("   ")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(null)
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarJsonInvalido() {

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume("{json-invalido")
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarJsonQueNoSeaObjeto() {

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume("[]")
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarEventoSinIdentificador() {

        ObjectNode json = crearJsonValido();

        json.remove("eventId");

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(json.toString())
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarTipoNoSoportado() {

        ObjectNode json = crearJsonValido();

        json.put("type", "shipment.deleted");

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(json.toString())
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarEstadoInvalido() {

        ObjectNode json = crearJsonValido();

        json.put("estadoNuevo", "DESCONOCIDO");

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(json.toString())
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarFechaAnteriorALaCreacion() {

        ObjectNode json = crearJsonValido();

        json.put(
                "timestamp",
                creadoEn.minusSeconds(60).toString()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(json.toString())
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarCreacionInconsistente() {

        ObjectNode json = crearJsonValido();

        json.put("estadoNuevo", "EN_RUTA");

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(json.toString())
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debeRechazarCambioAlMismoEstado() throws Exception {

        ShipmentEvent event = crearEvento(
                "shipment.status.changed",
                "EN_RUTA",
                "EN_RUTA"
        );

        String message =
                objectMapper.writeValueAsString(event);

        assertThrows(
                IllegalArgumentException.class,
                () -> listener.consume(message)
        );

        verifyNoInteractions(processor);
    }

    @Test
    void debePropagarErrorDeProcesamiento() throws Exception {

        ShipmentEvent event = crearEvento(
                "shipment.created",
                null,
                "CREADO"
        );

        IllegalStateException error =
                new IllegalStateException(
                        "PostgreSQL no disponible"
                );

        doThrow(error)
                .when(processor)
                .procesar(event);

        String message =
                objectMapper.writeValueAsString(event);

        IllegalStateException resultado = assertThrows(
                IllegalStateException.class,
                () -> listener.consume(message)
        );

        assertSame(error, resultado);

        verify(processor).procesar(event);
    }
}
