
package com.rutaexpress.ms_reportes.service;

import com.rutaexpress.ms_reportes.dto.ShipmentEvent;

public interface ShipmentEventProcessor {

    void procesar(ShipmentEvent event);
}
