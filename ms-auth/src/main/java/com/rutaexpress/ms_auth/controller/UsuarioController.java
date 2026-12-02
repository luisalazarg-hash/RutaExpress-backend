package com.rutaexpress.ms_auth.controller;

import com.rutaexpress.ms_auth.dto.CrearUsuarioRequest;
import com.rutaexpress.ms_auth.dto.UsuarioResponse;
import com.rutaexpress.ms_auth.service.UsuarioService;
import com.rutaexpress.ms_auth.dto.ActualizarEstadoUsuarioRequest;
import com.rutaexpress.ms_auth.dto.ActualizarRolUsuarioRequest;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(
            UsuarioService usuarioService
    ) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    @PreAuthorize(
        "@autorizacionService.tieneRol(authentication, T(com.rutaexpress.ms_auth.model.Rol).ADMIN)"
    )
    public List<UsuarioResponse> listarUsuarios() {

        return usuarioService.listarUsuarios();
    }

    @GetMapping("/{id}")
    @PreAuthorize(
        "@autorizacionService.tieneRol(authentication, T(com.rutaexpress.ms_auth.model.Rol).ADMIN)"
    )
    public UsuarioResponse obtenerUsuarioPorId(
            @PathVariable Long id
    ) {

        return usuarioService.obtenerUsuarioPorId(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(
        "@autorizacionService.tieneRol(authentication, T(com.rutaexpress.ms_auth.model.Rol).ADMIN)"
    )
    public UsuarioResponse crearUsuario(
            @Valid @RequestBody CrearUsuarioRequest request
    ) {

        return usuarioService.crearUsuario(request);
    }

    @RequestMapping(value = "/{id}", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @PreAuthorize(
        "@autorizacionService.tieneRol(authentication, T(com.rutaexpress.ms_auth.model.Rol).ADMIN)"
    )
    public UsuarioResponse actualizarDatos(
            @PathVariable Long id,
            @Valid @RequestBody ActualizarDatosUsuarioRequest request
    ) {
        return usuarioService.actualizarDatos(id, request.nombre(), request.email());
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize(
        "@autorizacionService.tieneRol(authentication, T(com.rutaexpress.ms_auth.model.Rol).ADMIN)"
    )
    public UsuarioResponse actualizarEstado(
            @PathVariable Long id,
            @Valid @RequestBody ActualizarEstadoUsuarioRequest request
    ) {

        return usuarioService.actualizarEstado(
                id,
                request.estado()
        );
    }

    @PatchMapping("/{id}/rol")
    @PreAuthorize(
        "@autorizacionService.tieneRol(authentication, T(com.rutaexpress.ms_auth.model.Rol).ADMIN)"
    )
    public UsuarioResponse actualizarRol(
            @PathVariable Long id,
            @Valid @RequestBody ActualizarRolUsuarioRequest request
    ) {

        return usuarioService.actualizarRol(
                id,
                request.rol(),
                request.empresaId()
        );
    }

    public record ActualizarDatosUsuarioRequest(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 150)
            String nombre,
            @NotBlank(message = "El correo es obligatorio")
            @Email(message = "El correo no tiene un formato válido")
            @Size(max = 255)
            String email
    ) {}

}