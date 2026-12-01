
package com.rutaexpress.ms_reportes.repository;

import com.rutaexpress.ms_reportes.model.ShipmentEventEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShipmentEventRepository
                extends JpaRepository<ShipmentEventEntity, UUID> {

        @Modifying
        @Query(value = """
                        INSERT INTO shipment_events (
                            event_id,
                            event_type,
                            event_timestamp,
                            trace_id,
                            correlation_id,
                            shipment_id,
                            producto_id,
                            estado_anterior,
                            estado_nuevo,
                            shipment_created_at,
                            actor_id,
                            event_source
                        )
                        VALUES (
                            :eventId,
                            :type,
                            :timestamp,
                            :traceId,
                            :correlationId,
                            :shipmentId,
                            :productoId,
                            :estadoAnterior,
                            :estadoNuevo,
                            :shipmentCreatedAt,
                            :actorId,
                            :source
                        )
                        ON CONFLICT (event_id) DO NOTHING
                        """, nativeQuery = true)
        int insertIfAbsent(
                        @Param("eventId") UUID eventId,
                        @Param("type") String type,
                        @Param("timestamp") Instant timestamp,
                        @Param("traceId") String traceId,
                        @Param("correlationId") String correlationId,
                        @Param("shipmentId") UUID shipmentId,
                        @Param("productoId") UUID productoId,
                        @Param("estadoAnterior") String estadoAnterior,
                        @Param("estadoNuevo") String estadoNuevo,
                        @Param("shipmentCreatedAt") Instant shipmentCreatedAt,
                        @Param("actorId") String actorId,
                        @Param("source") String source);

        List<ShipmentEventEntity> findByShipmentIdOrderByTimestampAscEventIdAsc(
                        UUID shipmentId);

        interface EnviosPorHoraProjection {

                Long getHoraEpoch();

                Long getCantidad();
        }

        @Query(value = """
                        WITH creaciones AS (
                            SELECT
                                shipment_id,
                                MIN(shipment_created_at) AS creado_en
                            FROM shipment_events
                            WHERE event_type = 'shipment.created'
                            GROUP BY shipment_id
                        )
                        SELECT
                            CAST(
                                FLOOR(EXTRACT(EPOCH FROM creado_en) / 3600)
                                * 3600 AS BIGINT
                            ) AS "horaEpoch",
                            COUNT(*) AS "cantidad"
                        FROM creaciones
                        WHERE creado_en >= :desde
                          AND creado_en < :hasta
                        GROUP BY 1
                        ORDER BY 1
                        """, nativeQuery = true)
        List<EnviosPorHoraProjection> calcularEnviosPorHora(
                        @Param("desde") Instant desde,
                        @Param("hasta") Instant hasta);

        @Query(value = """
                        WITH primeras_entregas AS (
                            SELECT DISTINCT ON (shipment_id)
                                shipment_id,
                                event_timestamp,
                                shipment_created_at
                            FROM shipment_events
                            WHERE event_type = 'shipment.status.changed'
                              AND estado_nuevo = 'ENTREGADO'
                            ORDER BY
                                shipment_id,
                                event_timestamp ASC,
                                event_id ASC
                        )
                        SELECT CAST(
                            AVG(
                                EXTRACT(
                                    EPOCH FROM (
                                        event_timestamp - shipment_created_at
                                    )
                                ) / 60.0
                            ) AS DOUBLE PRECISION
                        )
                        FROM primeras_entregas
                        WHERE event_timestamp >= :desde
                          AND event_timestamp < :hasta
                        """, nativeQuery = true)
        Double calcularLeadTimePromedio(
                        @Param("desde") Instant desde,
                        @Param("hasta") Instant hasta);

        interface EstadoActivoProjection {

                String getEstado();

                Long getCantidad();
        }

        @Query(value = """
                        WITH ultimos_estados AS (
                            SELECT DISTINCT ON (shipment_id)
                                shipment_id,
                                estado_nuevo
                            FROM shipment_events
                            WHERE event_timestamp < :hasta
                            ORDER BY
                                shipment_id,
                                event_timestamp DESC,
                                event_id DESC
                        )
                        SELECT
                            estado_nuevo AS "estado",
                            COUNT(*) AS "cantidad"
                        FROM ultimos_estados
                        WHERE estado_nuevo IN (
                            'CREADO',
                            'EN_PREPARACION',
                            'EN_RUTA'
                        )
                        GROUP BY estado_nuevo
                        ORDER BY estado_nuevo
                        """, nativeQuery = true)
        List<EstadoActivoProjection> calcularEstadosActivos(
                        @Param("hasta") Instant hasta);
}