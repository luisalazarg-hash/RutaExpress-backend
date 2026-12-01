
package com.rutaexpress.ms_reportes.service;

import com.rutaexpress.ms_reportes.dto.ReporteKpis;
import com.rutaexpress.ms_reportes.repository.ShipmentEventRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReporteKpisService {

    private final ShipmentEventRepository repository;

    public ReporteKpisService(
            ShipmentEventRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public ReporteKpis obtenerKpis() {

        Instant hasta = Instant.now();
        Instant desde = hasta.minus(24, ChronoUnit.HOURS);

        Map<Instant, Long> cantidadesPorHora =
                new HashMap<>();

        repository.calcularEnviosPorHora(desde, hasta)
                .forEach(resultado ->
                        cantidadesPorHora.put(
                                Instant.ofEpochSecond(
                                        resultado.getHoraEpoch()
                                ),
                                resultado.getCantidad()
                        )
                );

        List<ReporteKpis.EnviosPorHora> enviosPorHora =
                new ArrayList<>();

        Instant hora = desde.truncatedTo(ChronoUnit.HOURS);

        while (hora.isBefore(hasta)) {

            enviosPorHora.add(
                    new ReporteKpis.EnviosPorHora(
                            hora,
                            cantidadesPorHora.getOrDefault(
                                    hora,
                                    0L
                            )
                    )
            );

            hora = hora.plus(1, ChronoUnit.HOURS);
        }

        Double leadTimePromedio =
                repository.calcularLeadTimePromedio(
                        desde,
                        hasta
                );

        Map<String, Long> estadosActivos =
                new LinkedHashMap<>();

        estadosActivos.put("CREADO", 0L);
        estadosActivos.put("EN_PREPARACION", 0L);
        estadosActivos.put("EN_RUTA", 0L);

        repository.calcularEstadosActivos(hasta)
                .forEach(resultado ->
                        estadosActivos.put(
                                resultado.getEstado(),
                                resultado.getCantidad()
                        )
                );

        return new ReporteKpis(
                desde,
                hasta,
                enviosPorHora,
                leadTimePromedio,
                estadosActivos
        );
    }
}
