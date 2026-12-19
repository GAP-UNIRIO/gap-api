package com.gap.api.Controller;

import com.gap.api.Config.SecurityConfig;
import com.gap.api.Model.DTO.OrderTypeAvailabilityResponse;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.CustomOidcUserService;
import com.gap.api.Service.OrderTypeAvailabilityService;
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

import java.time.ZonedDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderTypeController.class)
@Import(SecurityConfig.class)
class OrderTypeControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private OrderTypeAvailabilityService availabilityService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private CustomOidcUserService customOidcUserService;

    @BeforeEach
    void allowCompletedUser() {
        when(userRepository.isCadasterCompleted(anyString())).thenReturn(true);
    }

    @Test
    @DisplayName("@spec:AC-229 PUT /courses/{id}/order-types/{tipo}/availability fecha o tipo no curso para o administrador")
    void updateAvailability_admin_returnsNewState() throws Exception {
        when(availabilityService.update(5L, Order.OrderType.TRANCAMENTO_DE_MATRICULA, false, "servidor@edu.unirio.br"))
                .thenReturn(new OrderTypeAvailabilityResponse(5L, Order.OrderType.TRANCAMENTO_DE_MATRICULA, false,
                        ZonedDateTime.parse("2026-12-19T12:00:00-03:00")));

        mockMvc.perform(put("/courses/5/order-types/TRANCAMENTO_DE_MATRICULA/availability").with(admin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"open\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.courseId").value(5))
                .andExpect(jsonPath("$.data.orderType").value("TRANCAMENTO_DE_MATRICULA"))
                .andExpect(jsonPath("$.data.open").value(false));
    }

    @Test
    @DisplayName("@spec:AC-229 PUT sem o campo open responde 400")
    void updateAvailability_missingOpen_returnsBadRequest() throws Exception {
        mockMvc.perform(put("/courses/5/order-types/TRANCAMENTO_DE_MATRICULA/availability").with(admin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("error"));
        verify(availabilityService, never()).update(anyLong(), any(), anyBoolean(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-229 PUT com tipo inexistente responde 400")
    void updateAvailability_unknownType_returnsBadRequest() throws Exception {
        mockMvc.perform(put("/courses/5/order-types/NAO_EXISTE/availability").with(admin()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"open\": false}"))
                .andExpect(status().isBadRequest());
        verify(availabilityService, never()).update(anyLong(), any(), anyBoolean(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-232 usuário sem papel de administrador recebe 403 ao alterar a abertura")
    void updateAvailability_basicUser_returnsForbidden() throws Exception {
        mockMvc.perform(put("/courses/5/order-types/TRANCAMENTO_DE_MATRICULA/availability").with(basic()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"open\": false}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value("error"));
        verify(availabilityService, never()).update(anyLong(), any(), anyBoolean(), anyString());
    }

    @Test
    @DisplayName("@spec:AC-231 GET /courses/{id}/order-types lista a situação de cada tipo para qualquer usuário logado")
    void findAll_basicUser_returnsAvailabilityList() throws Exception {
        when(availabilityService.findAll(5L)).thenReturn(List.of(
                new OrderTypeAvailabilityResponse(5L, Order.OrderType.TRANCAMENTO_DE_MATRICULA, false,
                        ZonedDateTime.parse("2026-12-19T12:00:00-03:00")),
                new OrderTypeAvailabilityResponse(5L, Order.OrderType.REVISAO_DE_PROVA, true, null)));

        mockMvc.perform(get("/courses/5/order-types").with(basic()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].orderType").value("TRANCAMENTO_DE_MATRICULA"))
                .andExpect(jsonPath("$.data[0].open").value(false))
                .andExpect(jsonPath("$.data[1].open").value(true));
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
