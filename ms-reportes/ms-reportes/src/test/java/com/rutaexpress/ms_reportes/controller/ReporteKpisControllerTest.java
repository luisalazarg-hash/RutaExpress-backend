
package com.rutaexpress.ms_reportes.controller;

import com.rutaexpress.ms_reportes.dto.ReporteKpis;
import com.rutaexpress.ms_reportes.service.ReporteKpisService;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReporteKpisControllerTest {

    private ReporteKpisService service;
    private MockMvc mockMvc;
    private ReporteKpis kpis;

    @BeforeEach
    void setUp() {

        service = mock(ReporteKpisService.class);

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new ReporteKpisController(service)
                )
                .build();

        kpis = new ReporteKpis(
                Instant.parse("2026-11-30T12:00:00Z"),
                Instant.parse("2026-12-01T12:00:00Z"),
                List.of(
                        new ReporteKpis.EnviosPorHora(
                                Instant.parse(
                                        "2026-12-01T10:00:00Z"
                                ),
                                8L
                        )
                ),
                90.5,
                Map.of(
                        "CREADO", 0L,
                        "EN_PREPARACION", 0L,
                        "EN_RUTA", 5L
                )
        );
    }

    @Test
    void debeDevolverKpisConRangoValido() throws Exception {

        when(service.obtenerKpis()).thenReturn(kpis);

        mockMvc.perform(
                get("/api/reports/kpis")
                        .param("range", "last24h")
                        .accept(MediaType.APPLICATION_JSON)
        )
                .andExpect(status().isOk())
                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_JSON
                        )
                )
                .andExpect(jsonPath("$.desde").exists())
                .andExpect(jsonPath("$.hasta").exists())
                .andExpect(
                        jsonPath("$.enviosPorHora[0].cantidad")
                                .value(8)
                )
                .andExpect(
                        jsonPath("$.leadTimePromedioMinutos")
                                .value(90.5)
                )
                .andExpect(
                        jsonPath("$.estadosActivos.CREADO")
                                .value(0)
                )
                .andExpect(
                        jsonPath("$.estadosActivos.EN_PREPARACION")
                                .value(0)
                )
                .andExpect(
                        jsonPath("$.estadosActivos.EN_RUTA")
                                .value(5)
                );

        verify(service).obtenerKpis();
    }

    @Test
    void debeUtilizarRangoPorDefecto() throws Exception {

        when(service.obtenerKpis()).thenReturn(kpis);

        mockMvc.perform(
                get("/api/reports/kpis")
        )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.leadTimePromedioMinutos")
                                .value(90.5)
                );

        verify(service).obtenerKpis();
    }

    @Test
    void debeRechazarRangoNoSoportado() throws Exception {

        mockMvc.perform(
                get("/api/reports/kpis")
                        .param("range", "last7d")
        )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
