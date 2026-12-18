package com.gap.api.Controller;

import com.gap.api.Config.SecurityConfig;
import com.gap.api.Model.DTO.NotificationResponse;
import com.gap.api.Model.Entity.User;
import com.gap.api.Repository.UserRepository;
import com.gap.api.Service.CustomOidcUserService;
import com.gap.api.Service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
class NotificationControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private NotificationService notificationService;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private CustomOidcUserService customOidcUserService;

    @BeforeEach
    void allowCompletedUser() {
        when(userRepository.isCadasterCompleted(anyString())).thenReturn(true);
    }

    @Test
    @DisplayName("@spec:AC-212 GET /notifications retorna lista no envelope padrão")
    void getNotifications_returnsBaseResponse() throws Exception {
        NotificationResponse response = new NotificationResponse(3L, "Approval pending", "Review order",
                false, "/orders/12", ZonedDateTime.parse("2026-12-17T12:00:00Z"), 12L);
        when(notificationService.getNotifications("reader@example.test")).thenReturn(List.of(response));

        mockMvc.perform(get("/notifications")
                        .with(oidcLogin().idToken(token -> token.claim("email", "reader@example.test"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data[0].id").value(3))
                .andExpect(jsonPath("$.data[0].isRead").value(false))
                .andExpect(jsonPath("$.data[0].orderId").value(12));
    }

    @Test
    @DisplayName("@spec:AC-214 PATCH /notifications/{id}/read retorna o estado atualizado")
    void markAsRead_returnsUpdatedNotification() throws Exception {
        NotificationResponse response = new NotificationResponse(3L, "Approval pending", "Review order",
                true, "/orders/12", ZonedDateTime.parse("2026-12-17T12:00:00Z"), 12L);
        when(notificationService.markAsRead(3L, "reader@example.test")).thenReturn(response);

        mockMvc.perform(patch("/notifications/3/read")
                        .with(oidcLogin().idToken(token -> token.claim("email", "reader@example.test")))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.data.isRead").value(true));
    }
}
