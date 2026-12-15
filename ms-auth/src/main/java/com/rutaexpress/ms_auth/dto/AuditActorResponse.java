package com.rutaexpress.ms_auth.dto;

import java.util.UUID;

public record AuditActorResponse(
        UUID actorId,
        String nombre,
        String email
) {
}
