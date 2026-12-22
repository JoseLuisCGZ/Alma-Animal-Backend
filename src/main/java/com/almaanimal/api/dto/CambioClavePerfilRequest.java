package com.almaanimal.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CambioClavePerfilRequest(
        @NotBlank @Size(max = 72) String actual,
        @NotBlank @Size(min = 12, max = 64) String nueva) {}
