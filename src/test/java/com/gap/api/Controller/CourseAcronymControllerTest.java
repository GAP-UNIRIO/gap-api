package com.gap.api.Controller;

import com.gap.api.Config.SecurityConfig;
import com.gap.api.Model.DTO.CourseResponse;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.CustomOidcUserService;
import com.gap.api.Service.Interface.ICourseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CourseController.class)
@Import(SecurityConfig.class)
class CourseAcronymControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ICourseService service;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private CustomOidcUserService customOidcUserService;

    @BeforeEach
    void allowCompletedUser() {
        when(userRepository.isCadasterCompleted(anyString())).thenReturn(true);
    }

    @Test
    @DisplayName("@spec:AC-227 administrador cadastra a sigla do curso por PATCH /courses/{id}/acronym")
    void updateAcronym_admin_returnsCourseWithAcronym() throws Exception {
        when(service.updateAcronym(1L, "bsi")).thenReturn(new CourseResponse(1L, "Sistemas de Informação",
                null, null, null, null, null, null, null, null, null, "BSI"));

        mockMvc.perform(patch("/courses/1/acronym").with(admin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acronym\": \"bsi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.acronym").value("BSI"));
    }

    @Test
    @DisplayName("@spec:AC-227 sigla com espaço ou símbolo responde 400")
    void updateAcronym_invalidAcronym_returnsBadRequest() throws Exception {
        mockMvc.perform(patch("/courses/1/acronym").with(admin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acronym\": \"B S-I\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));
        verify(service, never()).updateAcronym(anyLong(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-227 sigla no formato reservado C seguido de números responde 400")
    void updateAcronym_reservedCourseCode_returnsBadRequest() throws Exception {
        mockMvc.perform(patch("/courses/1/acronym").with(admin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acronym\": \"C12\"}"))
                .andExpect(status().isBadRequest());
        verify(service, never()).updateAcronym(anyLong(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-227 usuário sem papel de administrador não altera a sigla")
    void updateAcronym_basicUser_returnsForbidden() throws Exception {
        mockMvc.perform(patch("/courses/1/acronym").with(basic()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"acronym\": \"BSI\"}"))
                .andExpect(status().isForbidden());
        verify(service, never()).updateAcronym(anyLong(), anyString());
    }

    private RequestPostProcessor basic() {
        return oidcLogin().idToken(token -> token.claim("email", "aluno@edu.unirio.br"))
                .authorities(new SimpleGrantedAuthority("ROLE_BASIC"));
    }

    private RequestPostProcessor admin() {
        return oidcLogin().idToken(token -> token.claim("email", "servidor@edu.unirio.br"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
