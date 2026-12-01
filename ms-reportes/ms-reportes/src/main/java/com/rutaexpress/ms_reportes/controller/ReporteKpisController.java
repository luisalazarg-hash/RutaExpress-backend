
package com.rutaexpress.ms_reportes.controller;

import com.rutaexpress.ms_reportes.dto.ReporteKpis;
import com.rutaexpress.ms_reportes.service.ReporteKpisService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/reports")
public class ReporteKpisController {

    private final ReporteKpisService service;

    public ReporteKpisController(
            ReporteKpisService service
    ) {
        this.service = service;
    }

    @GetMapping("/kpis")
    public ReporteKpis obtenerKpis(
            @RequestParam(defaultValue = "last24h")
            String range
    ) {

        if (!"last24h".equals(range)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El rango permitido es last24h"
            );
        }

        return service.obtenerKpis();
    }
}
