package com.gap.api.Model.DTO;

import jakarta.validation.constraints.NotNull;

public record OrderTypeAvailabilityRequest(@NotNull(message = "Informe se o tipo está aberto (open).") Boolean open) { }
