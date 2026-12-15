package com.rutaexpress.ms_auth.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record AuditActorLookupRequest(
        @NotEmpty
        @Size(max = 500)
        List<@NotNull UUID> actorIds
) {
}
