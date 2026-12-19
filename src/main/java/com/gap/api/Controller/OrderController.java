package com.gap.api.Controller;

import com.gap.api.Model.DTO.*;
import com.gap.api.Service.Interface.IOrderService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/orders")
public class OrderController {
    private final IOrderService orderService;
    public OrderController(IOrderService orderService) { this.orderService = orderService; }

    @GetMapping
    public ResponseEntity<BaseResponse<List<OrderResponse>>> findAll(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            Authentication authentication,
            @RequestParam String scope,
            @RequestParam(required = false) String status) {
        boolean administrator = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        return ResponseEntity.ok(BaseResponse.success("Orders retrieved.",
                orderService.findAll(scope, status, authenticatedUser.getEmail(), administrator)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BaseResponse<OrderResponse>> findById(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            Authentication authentication,
            @PathVariable Long id) {
        boolean administrator = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        return ResponseEntity.ok(BaseResponse.success("Order retrieved.",
                orderService.findById(id, authenticatedUser.getEmail(), administrator)));
    }

    @PostMapping("/annex-upload")
    public ResponseEntity<BaseResponse<AnnexUploadResponse>> generateUpload(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            @Valid @RequestBody AnnexUploadRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Upload authorization created.",
                orderService.generateAnnexUploadUrl(request, authenticatedUser.getEmail())));
    }
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<BaseResponse<OrderResponse>> cancel(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(BaseResponse.success("Order cancelled.",
                orderService.cancel(id, authenticatedUser.getEmail())));
    }

    @PatchMapping("/{orderId}/approval-stages/{stageId}/decision")
    public ResponseEntity<BaseResponse<OrderResponse>> decideStage(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            @PathVariable Long orderId,
            @PathVariable Long stageId,
            @Valid @RequestBody ApprovalDecisionRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Approval stage decided.",
                orderService.decideStage(orderId, stageId, request, authenticatedUser.getEmail())));
    }

    @PatchMapping("/{id}/complete")
    public ResponseEntity<BaseResponse<OrderResponse>> complete(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            @PathVariable("id") Long id) {
        return ResponseEntity.ok(BaseResponse.success("Order completed.",
                orderService.complete(id, authenticatedUser.getEmail())));
    }
    @PostMapping
    public ResponseEntity<BaseResponse<OrderResponse>> create(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            @Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.success("Order created.",
                        orderService.create(request, authenticatedUser.getEmail())));
    }
}
