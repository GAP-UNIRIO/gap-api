package com.gap.api.Model.DTO;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CourseRequest(
        @NotBlank String name,
        @NotNull Long directorId,
        @NotNull Long coordinatorId,
        @NotNull Long secretaryId,
        @NotNull Long departmentId,
        @NotNull Long reitoriaId,
        @NotNull Long coordenacaoId,
        @NotNull Long direcaoId,
        @NotNull Long secretariaId,
        @NotNull Long escolaId,
        @Pattern(regexp = "^(?![Cc][0-9]+$)[A-Za-z0-9]{2,10}$",
                message = "A sigla deve ter de 2 a 10 letras ou números, sem espaços, e não pode ser C seguido só de números.") String acronym
) {
    public CourseRequest(String name, Long directorId, Long coordinatorId, Long secretaryId, Long departmentId,
                         Long reitoriaId, Long coordenacaoId, Long direcaoId, Long secretariaId, Long escolaId) {
        this(name, directorId, coordinatorId, secretaryId, departmentId,
                reitoriaId, coordenacaoId, direcaoId, secretariaId, escolaId, null);
    }

    public CourseRequest(String name, Long directorId, Long coordinatorId, Long secretaryId, Long departmentId) {
        this(name, directorId, coordinatorId, secretaryId, departmentId, null, null, null, null, null, null);
    }
}
