package com.gap.api.Controller;

import com.gap.api.Model.DTO.BaseResponse;
import com.gap.api.Model.DTO.OrderSensitiveDataResponse;
import com.gap.api.Model.Entity.Role;
import com.gap.api.Service.OrderSensitiveDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders/{orderId}/sensitive-data")
@RequiredArgsConstructor
public class OrderSensitiveDataController {

    private final OrderSensitiveDataService sensitiveDataService;

    @GetMapping
    public ResponseEntity<BaseResponse<OrderSensitiveDataResponse>> read(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            Authentication authentication,
            @PathVariable("orderId") Long orderId) {
        boolean administrator = authentication.getAuthorities().stream()
                .anyMatch(authority -> Role.ADMIN.equals(authority.getAuthority()));
        return ResponseEntity.ok(BaseResponse.success("Sensitive data retrieved successfully.",
                sensitiveDataService.read(orderId, authenticatedUser.getEmail(), administrator)));
    }
}
