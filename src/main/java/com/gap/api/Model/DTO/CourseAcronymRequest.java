package com.gap.api.Model.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CourseAcronymRequest(
        @NotBlank(message = "A sigla é obrigatória.")
        @Pattern(regexp = "^(?![Cc][0-9]+$)[A-Za-z0-9]{2,10}$",
                message = "A sigla deve ter de 2 a 10 letras ou números, sem espaços, e não pode ser C seguido só de números.") String acronym) { }
