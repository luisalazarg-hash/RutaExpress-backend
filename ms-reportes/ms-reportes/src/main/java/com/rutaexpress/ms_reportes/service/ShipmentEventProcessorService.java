
package com.rutaexpress.ms_reportes.service;

import com.rutaexpress.ms_reportes.dto.ShipmentEvent;
import com.rutaexpress.ms_reportes.repository.ShipmentEventRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShipmentEventProcessorService
        implements ShipmentEventProcessor {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ShipmentEventProcessorService.class
            );

    private final ShipmentEventRepository repository;

    public ShipmentEventProcessorService(
            ShipmentEventRepository repository
    ) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void procesar(ShipmentEvent event) {

        int filasInsertadas = repository.insertIfAbsent(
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

        if (filasInsertadas == 0) {

            log.info(
                    "Evento duplicado de reporteria ignorado. "
                            + "eventId={}, shipmentId={}, traceId={}",
                    event.eventId(),
                    event.shipmentId(),
                    event.traceId()
            );

            return;
        }

        log.info(
                "Evento de reporteria insertado. "
                        + "eventId={}, type={}, shipmentId={}, traceId={}",
                event.eventId(),
                event.type(),
                event.shipmentId(),
                event.traceId()
        );
    }
}
