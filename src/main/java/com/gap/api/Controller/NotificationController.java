package com.gap.api.Controller;

import com.gap.api.Model.DTO.BaseResponse;
import com.gap.api.Model.DTO.NotificationResponse;
import com.gap.api.Service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public ResponseEntity<BaseResponse<List<NotificationResponse>>> getNotifications(
            @AuthenticationPrincipal OidcUser authenticatedUser) {
        return ResponseEntity.ok(BaseResponse.success("Notifications retrieved successfully.",
                notificationService.getNotifications(authenticatedUser.getEmail())));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<BaseResponse<NotificationResponse>> markAsRead(
            @PathVariable Long id,
            @AuthenticationPrincipal OidcUser authenticatedUser) {
        return ResponseEntity.ok(BaseResponse.success("Notification marked as read.",
                notificationService.markAsRead(id, authenticatedUser.getEmail())));
    }
}
