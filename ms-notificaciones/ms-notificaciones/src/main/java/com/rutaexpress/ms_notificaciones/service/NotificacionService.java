package com.rutaexpress.ms_notificaciones.service;

import com.rutaexpress.ms_notificaciones.model.Notificacion;
import com.rutaexpress.ms_notificaciones.model.CanalNotificacion;
import com.rutaexpress.ms_notificaciones.repository.NotificacionRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class NotificacionService {
    private final NotificacionRepository repository;

    public NotificacionService(NotificacionRepository repository) {
        this.repository = repository;
    }

    public Notificacion guardar(Notificacion notificacion) { return repository.save(notificacion); }
    public List<Notificacion> listarPorEnvio(UUID envioId) { return repository.findByEnvioId(envioId); }
    public List<Notificacion> listarTodos() { return repository.findAll(); }
    public Notificacion obtener(UUID id) { return repository.findById(id).orElseThrow(); }
    public Notificacion actualizar(UUID id, UUID envioId, String destinatario, String mensaje,
                                  CanalNotificacion canal) {
        Notificacion notificacion = obtener(id);
        notificacion.setEnvioId(envioId);
        notificacion.setDestinatario(destinatario);
        notificacion.setMensaje(mensaje);
        notificacion.setCanal(canal);
        return repository.save(notificacion);
    }
    public void eliminar(UUID id) { repository.delete(obtener(id)); }
    public boolean existeEvento(String eventId) {
        return eventId != null && repository.existsByEventId(eventId);
    }
}
