package com.gap.api.Controller;

import com.gap.api.Config.SecurityConfig;
import com.gap.api.Model.DTO.OrderSensitiveDataResponse;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.CustomOidcUserService;
import com.gap.api.Service.OrderSensitiveDataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.ZonedDateTime;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderSensitiveDataController.class)
@Import(SecurityConfig.class)
class OrderSensitiveDataControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private OrderSensitiveDataService sensitiveDataService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private CustomOidcUserService customOidcUserService;

    @BeforeEach
    void allowCompletedUser() {
        when(userRepository.isCadasterCompleted(anyString())).thenReturn(true);
    }

    @Test
    @DisplayName("@spec:AC-238 GET /orders/{id}/sensitive-data devolve os dados para o administrador que recebe a solicitação")
    void read_admin_returnsData() throws Exception {
        when(sensitiveDataService.read(23L, "servidor@edu.unirio.br", true)).thenReturn(
                new OrderSensitiveDataResponse(23L, Map.of("medicalJustification", "atestado"),
                        ZonedDateTime.parse("2026-12-19T12:00:00-03:00")));

        mockMvc.perform(get("/orders/23/sensitive-data")
                        .with(oidcLogin().idToken(token -> token.claim("email", "servidor@edu.unirio.br"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(23))
                .andExpect(jsonPath("$.data.data.medicalJustification").value("atestado"));
    }

    @Test
    @DisplayName("@spec:AC-239 usuário sem papel de administrador recebe 404 no envelope padrão")
    void read_basicUser_returnsNotFound() throws Exception {
        when(sensitiveDataService.read(23L, "aluno@edu.unirio.br", false))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Dados sensíveis não encontrados para a solicitação."));

        mockMvc.perform(get("/orders/23/sensitive-data")
                        .with(oidcLogin().idToken(token -> token.claim("email", "aluno@edu.unirio.br"))
                                .authorities(new SimpleGrantedAuthority("ROLE_BASIC"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("error"));
    }
}
