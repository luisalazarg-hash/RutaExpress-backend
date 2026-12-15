
package cl.rutaexpress.audit.repository;

import cl.rutaexpress.audit.model.AuditEvent;
import cl.rutaexpress.audit.model.AuditEventEntity;
import cl.rutaexpress.audit.model.AuditFilter;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaAuditEventRepository
        implements AuditEventRepository, AuditEventQueryRepository {

    private static final Logger log =
            LoggerFactory.getLogger(JpaAuditEventRepository.class);

    private final SpringDataAuditRepository dataRepository;

    public JpaAuditEventRepository(
            SpringDataAuditRepository dataRepository
    ) {
        this.dataRepository = dataRepository;
    }

    @Override
    public AuditEvent save(AuditEvent event) {

        return dataRepository.save(
                new AuditEventEntity(event)
        ).toModel();
    }

    @Override
    @Transactional
    public AuditEvent saveIfAbsent(AuditEvent event) {

        int inserted = dataRepository.insertIfAbsent(
                event.eventId(),
                event.shipmentId(),
                event.type(),
                event.actor(),
                event.actorName(),
                event.timestamp(),
                event.source(),
                event.traceId(),
                event.correlationId(),
                event.estadoAnterior(),
                event.estadoNuevo()
        );

        if (inserted == 0) {

            log.info(
                    "Evento de auditoria ya registrado. eventId={}",
                    event.eventId()
            );

        } else {

            log.info(
                    "Nuevo registro de auditoria insertado. eventId={}",
                    event.eventId()
            );
        }

        return dataRepository.findById(event.eventId())
                .map(AuditEventEntity::toModel)
                .orElseThrow(() -> new IllegalStateException(
                        "No se encontro el registro de auditoria: "
                                + event.eventId()
                ));
    }

    @Override
    public List<AuditEvent> findByShipmentId(UUID shipmentId) {

        return dataRepository
                .findByShipmentIdOrderByTimestampAsc(shipmentId)
                .stream()
                .map(AuditEventEntity::toModel)
                .toList();
    }

    @Override
    public List<AuditEvent> search(AuditFilter filter) {

        return dataRepository.findAll()
                .stream()
                .map(AuditEventEntity::toModel)
                .filter(filter::matches)
                .toList();
    }
}
