
package com.rutaexpress.ms_reportes.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ReporteKpis(
        Instant desde,
        Instant hasta,
        List<EnviosPorHora> enviosPorHora,
        Double leadTimePromedioMinutos,
        Map<String, Long> estadosActivos
) {

    public record EnviosPorHora(
            Instant hora,
            long cantidad
    ) {
    }
}
