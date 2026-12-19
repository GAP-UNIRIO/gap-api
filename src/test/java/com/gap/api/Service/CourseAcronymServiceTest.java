package com.gap.api.Service;

import com.gap.api.Model.DTO.CourseRequest;
import com.gap.api.Model.DTO.CourseResponse;
import com.gap.api.Model.Entity.Course;
import com.gap.api.Model.Entity.OrgUnit;
import com.gap.api.Model.Entity.Role;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.CourseRepository;
import com.gap.api.Repository.OrgUnitRepository;
import com.gap.api.Repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseAcronymServiceTest {

    @Mock private CourseRepository repository;
    @Mock private UserRepository userRepository;
    @Mock private OrgUnitRepository orgUnitRepository;
    @InjectMocks private CourseService service;

    @Test
    @DisplayName("@spec:AC-227 grava a sigla do curso em maiúsculas e a devolve na resposta")
    void updateAcronym_normalizesAndReturnsAcronym() {
        Course course = new Course();
        course.setId(1L);
        course.setName("Sistemas de Informação");
        when(repository.findById(1L)).thenReturn(Optional.of(course));
        when(repository.save(course)).thenReturn(course);

        CourseResponse response = service.updateAcronym(1L, " bsi ");

        assertThat(course.getAcronym()).isEqualTo("BSI");
        assertThat(response.acronym()).isEqualTo("BSI");
    }

    @Test
    @DisplayName("@spec:AC-227 curso inexistente responde 404 ao cadastrar a sigla")
    void updateAcronym_missingCourse_returnsNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateAcronym(99L, "BSI"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("@spec:AC-227 PUT /courses sem sigla mantém a sigla já cadastrada")
    void update_withoutAcronym_keepsExistingAcronym() {
        Course course = new Course();
        course.setId(1L);
        course.setName("Sistemas de Informação");
        course.setAcronym("BSI");
        when(repository.findById(1L)).thenReturn(Optional.of(course));
        when(repository.save(course)).thenReturn(course);
        when(userRepository.findById(10L)).thenReturn(Optional.of(userWithRole(10L, "DIRECTOR")));
        when(userRepository.findById(20L)).thenReturn(Optional.of(userWithRole(20L, "COORDINATOR")));
        when(userRepository.findById(30L)).thenReturn(Optional.of(userWithRole(30L, "SECRETARY")));
        when(orgUnitRepository.findById(40L)).thenReturn(Optional.of(unit(40L, OrgUnit.OrgUnitType.DEPARTAMENTO)));
        when(orgUnitRepository.findById(41L)).thenReturn(Optional.of(unit(41L, OrgUnit.OrgUnitType.REITORIA)));
        when(orgUnitRepository.findById(42L)).thenReturn(Optional.of(unit(42L, OrgUnit.OrgUnitType.COORDENACAO)));
        when(orgUnitRepository.findById(43L)).thenReturn(Optional.of(unit(43L, OrgUnit.OrgUnitType.DIRECAO)));
        when(orgUnitRepository.findById(44L)).thenReturn(Optional.of(unit(44L, OrgUnit.OrgUnitType.SECRETARIA)));
        when(orgUnitRepository.findById(45L)).thenReturn(Optional.of(unit(45L, OrgUnit.OrgUnitType.ESCOLA)));

        service.update(1L, new CourseRequest("Sistemas de Informação", 10L, 20L, 30L, 40L,
                41L, 42L, 43L, 44L, 45L));

        assertThat(course.getAcronym()).isEqualTo("BSI");
    }

    private User userWithRole(Long id, String authority) {
        User user = new User();
        user.setId(id);
        user.setEmail("user" + id + "@edu.unirio.br");
        user.addRole(new Role(null, authority));
        return user;
    }

    private OrgUnit unit(Long id, OrgUnit.OrgUnitType type) {
        OrgUnit unit = new OrgUnit();
        unit.setId(id);
        unit.setType(type);
        unit.setName(type.name() + " " + id);
        return unit;
    }
}
