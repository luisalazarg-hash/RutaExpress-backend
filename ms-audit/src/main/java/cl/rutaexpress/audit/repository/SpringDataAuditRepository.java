
package cl.rutaexpress.audit.repository;

import cl.rutaexpress.audit.model.AuditEventEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataAuditRepository
        extends JpaRepository<AuditEventEntity, UUID> {

    List<AuditEventEntity> findByShipmentIdOrderByTimestampAsc(
            UUID shipmentId
    );

    @Modifying
    @Query(value = """
            INSERT INTO audit_events (
                event_id,
                shipment_id,
                type,
                actor,
                actor_name,
                timestamp,
                source,
                trace_id,
                correlation_id,
                estado_anterior,
                estado_nuevo
            )
            VALUES (
                :eventId,
                :shipmentId,
                :type,
                :actor,
                :actorName,
                :timestamp,
                :source,
                :traceId,
                :correlationId,
                :estadoAnterior,
                :estadoNuevo
            )
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("eventId") UUID eventId,
            @Param("shipmentId") UUID shipmentId,
            @Param("type") String type,
            @Param("actor") String actor,
            @Param("actorName") String actorName,
            @Param("timestamp") Instant timestamp,
            @Param("source") String source,
            @Param("traceId") String traceId,
            @Param("correlationId") String correlationId,
            @Param("estadoAnterior") String estadoAnterior,
            @Param("estadoNuevo") String estadoNuevo
    );
}
