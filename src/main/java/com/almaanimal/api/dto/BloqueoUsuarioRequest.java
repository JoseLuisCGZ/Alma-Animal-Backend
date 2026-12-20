package com.almaanimal.api.dto;
import jakarta.validation.constraints.NotNull;
public record BloqueoUsuarioRequest(@NotNull Boolean bloqueado) {}
