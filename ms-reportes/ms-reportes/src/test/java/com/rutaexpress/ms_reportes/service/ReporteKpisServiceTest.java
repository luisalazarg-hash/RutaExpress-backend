
package com.rutaexpress.ms_reportes.service;

import com.rutaexpress.ms_reportes.dto.ReporteKpis;
import com.rutaexpress.ms_reportes.repository.ShipmentEventRepository;
import com.rutaexpress.ms_reportes.repository.ShipmentEventRepository.EnviosPorHoraProjection;
import com.rutaexpress.ms_reportes.repository.ShipmentEventRepository.EstadoActivoProjection;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

class ReporteKpisServiceTest {

    private ShipmentEventRepository repository;
    private ReporteKpisService service;

    @BeforeEach
    void setUp() {

        repository = mock(ShipmentEventRepository.class);

        service = new ReporteKpisService(repository);
    }

    @Test
    void debeDevolverMetricasVaciasCuandoNoExistenEventos() {

        when(repository.calcularEnviosPorHora(
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(List.of());

        when(repository.calcularLeadTimePromedio(
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(null);

        when(repository.calcularEstadosActivos(
                any(Instant.class)
        )).thenReturn(List.of());

        ReporteKpis resultado = service.obtenerKpis();

        assertNull(resultado.leadTimePromedioMinutos());

        assertEquals(
                Map.of(
                        "CREADO", 0L,
                        "EN_PREPARACION", 0L,
                        "EN_RUTA", 0L
                ),
                resultado.estadosActivos()
        );

        assertFalse(resultado.enviosPorHora().isEmpty());

        assertTrue(
                resultado.enviosPorHora()
                        .stream()
                        .allMatch(hora -> hora.cantidad() == 0)
        );
    }

    @Test
    void debeConstruirMetricasConEventosExistentes() {

        Instant hora = Instant.now()
                .truncatedTo(ChronoUnit.HOURS)
                .minus(2, ChronoUnit.HOURS);

        EnviosPorHoraProjection envios =
                mock(EnviosPorHoraProjection.class);

        when(envios.getHoraEpoch())
                .thenReturn(hora.getEpochSecond());

        when(envios.getCantidad())
                .thenReturn(8L);

        EstadoActivoProjection estado =
                mock(EstadoActivoProjection.class);

        when(estado.getEstado())
                .thenReturn("EN_RUTA");

        when(estado.getCantidad())
                .thenReturn(5L);

        when(repository.calcularEnviosPorHora(
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(List.of(envios));

        when(repository.calcularLeadTimePromedio(
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(90.5);

        when(repository.calcularEstadosActivos(
                any(Instant.class)
        )).thenReturn(List.of(estado));

        ReporteKpis resultado = service.obtenerKpis();

        assertEquals(
                90.5,
                resultado.leadTimePromedioMinutos(),
                0.001
        );

        assertEquals(
                Map.of(
                        "CREADO", 0L,
                        "EN_PREPARACION", 0L,
                        "EN_RUTA", 5L
                ),
                resultado.estadosActivos()
        );

        ReporteKpis.EnviosPorHora horaEncontrada =
                resultado.enviosPorHora()
                        .stream()
                        .filter(item -> item.hora().equals(hora))
                        .findFirst()
                        .orElseThrow();

        assertEquals(8L, horaEncontrada.cantidad());

        long totalEnvios = resultado.enviosPorHora()
                .stream()
                .mapToLong(ReporteKpis.EnviosPorHora::cantidad)
                .sum();

        assertEquals(8L, totalEnvios);
    }

    @Test
    void debeUtilizarRangoDe24HorasConsistente() {

        when(repository.calcularEnviosPorHora(
                any(Instant.class),
                any(Instant.class)
        )).thenReturn(List.of());

        when(repository.calcularEstadosActivos(
                any(Instant.class)
        )).thenReturn(List.of());

        ReporteKpis resultado = service.obtenerKpis();

        assertEquals(
                Duration.ofHours(24),
                Duration.between(
                        resultado.desde(),
                        resultado.hasta()
                )
        );

        verify(repository).calcularEnviosPorHora(
                resultado.desde(),
                resultado.hasta()
        );

        verify(repository).calcularLeadTimePromedio(
                resultado.desde(),
                resultado.hasta()
        );

        verify(repository).calcularEstadosActivos(
                resultado.hasta()
        );

        List<ReporteKpis.EnviosPorHora> horas =
                resultado.enviosPorHora();

        assertTrue(
                horas.size() == 24 || horas.size() == 25
        );

        assertEquals(
                resultado.desde()
                        .truncatedTo(ChronoUnit.HOURS),
                horas.get(0).hora()
        );

        for (int i = 1; i < horas.size(); i++) {

            assertEquals(
                    horas.get(i - 1).hora()
                            .plus(1, ChronoUnit.HOURS),
                    horas.get(i).hora()
            );
        }

        assertTrue(
                horas.get(horas.size() - 1)
                        .hora()
                        .isBefore(resultado.hasta())
        );

        verifyNoMoreInteractions(repository);
    }

    @Test
    void debePropagarErrorDeBaseDeDatos() {

        IllegalStateException error =
                new IllegalStateException(
                        "PostgreSQL no disponible"
                );

        when(repository.calcularEnviosPorHora(
                any(Instant.class),
                any(Instant.class)
        )).thenThrow(error);

        IllegalStateException resultado = assertThrows(
                IllegalStateException.class,
                () -> service.obtenerKpis()
        );

        assertSame(error, resultado);

        verify(repository, never())
                .calcularLeadTimePromedio(
                        any(Instant.class),
                        any(Instant.class)
                );

        verify(repository, never())
                .calcularEstadosActivos(
                        any(Instant.class)
                );
    }
}
