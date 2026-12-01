
package cl.rutaexpress.audit.model;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuditKafkaFilterTest {

    private static final Instant TIMESTAMP =
            Instant.parse("2026-12-01T19:00:00Z");

    private static final String ACTOR = "usuario-prueba";

    private static final String SOURCE = "ms-envios";

    private AuditEvent crearEvento(
            String type,
            String estadoNuevo
    ) {

        UUID shipmentId = UUID.randomUUID();

        return new AuditEvent(
                UUID.randomUUID(),
                shipmentId,
                type,
                ACTOR,
                TIMESTAMP,
                SOURCE,
                "4bf92f3577b34da6a3ce929d0e0e4736",
                shipmentId.toString(),
                null,
                estadoNuevo
        );
    }

    private AuditFilter filtroPorTipo(AuditEventType type) {

        return new AuditFilter(
                null,
                type,
                null,
                null,
                null
        );
    }

    @Test
    void debeReconocerEventoDeCreacion() {

        AuditEvent event = crearEvento(
                "shipment.created",
                "CREADO"
        );

        assertTrue(
                filtroPorTipo(AuditEventType.CREATED)
                        .matches(event)
        );

        assertFalse(
                filtroPorTipo(AuditEventType.DELIVERED)
                        .matches(event)
        );

        assertFalse(
                filtroPorTipo(AuditEventType.UPDATED)
                        .matches(event)
        );
    }

    @Test
    void debeReconocerCambiosDeEstado() {

        assertAll(
                () -> assertTrue(
                        filtroPorTipo(AuditEventType.IN_ROUTE)
                                .matches(crearEvento(
                                        "shipment.status.changed",
                                        "EN_RUTA"
                                ))
                ),
                () -> assertTrue(
                        filtroPorTipo(AuditEventType.DELIVERED)
                                .matches(crearEvento(
                                        "shipment.status.changed",
                                        "ENTREGADO"
                                ))
                ),
                () -> assertTrue(
                        filtroPorTipo(AuditEventType.CANCELLED)
                                .matches(crearEvento(
                                        "shipment.status.changed",
                                        "CANCELADO"
                                ))
                ),
                () -> assertFalse(
                        filtroPorTipo(AuditEventType.DELIVERED)
                                .matches(crearEvento(
                                        "shipment.status.changed",
                                        "EN_RUTA"
                                ))
                )
        );
    }

    @Test
    void updatedDebeReconocerCambiosDeEstado() {

        AuditFilter filter =
                filtroPorTipo(AuditEventType.UPDATED);

        for (String estado : new String[]{
                "EN_PREPARACION",
                "EN_RUTA",
                "ENTREGADO",
                "CANCELADO"
        }) {

            assertTrue(
                    filter.matches(crearEvento(
                            "shipment.status.changed",
                            estado
                    ))
            );
        }
    }

    @Test
    void debeMantenerCompatibilidadConEventosAntiguos() {

        for (AuditEventType type : AuditEventType.values()) {

            AuditEvent event = new AuditEvent(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    type.name(),
                    ACTOR,
                    TIMESTAMP,
                    SOURCE
            );

            assertTrue(
                    filtroPorTipo(type).matches(event)
            );
        }

        AuditEvent preparacion = crearEvento(
                "shipment.status.changed",
                "EN_PREPARACION"
        );

        assertFalse(
                filtroPorTipo(AuditEventType.ACCEPTED)
                        .matches(preparacion)
        );

        assertFalse(
                filtroPorTipo(AuditEventType.IN_WAREHOUSE)
                        .matches(preparacion)
        );
    }

    @Test
    void debeAplicarFiltrosCombinados() {

        AuditEvent event = crearEvento(
                "shipment.status.changed",
                "ENTREGADO"
        );

        AuditFilter correcto = new AuditFilter(
                ACTOR,
                AuditEventType.DELIVERED,
                TIMESTAMP,
                TIMESTAMP,
                SOURCE
        );

        AuditFilter actorIncorrecto = new AuditFilter(
                "otro-usuario",
                AuditEventType.DELIVERED,
                null,
                null,
                SOURCE
        );

        AuditFilter origenIncorrecto = new AuditFilter(
                ACTOR,
                AuditEventType.DELIVERED,
                null,
                null,
                "ms-reportes"
        );

        AuditFilter fechaDesdeIncorrecta = new AuditFilter(
                ACTOR,
                AuditEventType.DELIVERED,
                TIMESTAMP.plusSeconds(1),
                null,
                SOURCE
        );

        AuditFilter fechaHastaIncorrecta = new AuditFilter(
                ACTOR,
                AuditEventType.DELIVERED,
                null,
                TIMESTAMP.minusSeconds(1),
                SOURCE
        );

        assertAll(
                () -> assertTrue(correcto.matches(event)),
                () -> assertFalse(actorIncorrecto.matches(event)),
                () -> assertFalse(origenIncorrecto.matches(event)),
                () -> assertFalse(fechaDesdeIncorrecta.matches(event)),
                () -> assertFalse(fechaHastaIncorrecta.matches(event))
        );
    }

    @Test
    void debePermitirBusquedaSinFiltros() {

        AuditFilter filter = new AuditFilter(
                null,
                null,
                null,
                null,
                null
        );

        AuditEvent event = crearEvento(
                "shipment.created",
                "CREADO"
        );

        assertTrue(filter.matches(event));
    }
}
