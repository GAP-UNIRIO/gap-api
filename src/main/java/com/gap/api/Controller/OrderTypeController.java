package com.gap.api.Controller;

import com.gap.api.Model.DTO.BaseResponse;
import com.gap.api.Model.DTO.OrderTypeAvailabilityRequest;
import com.gap.api.Model.DTO.OrderTypeAvailabilityResponse;
import com.gap.api.Model.Entity.Order;
import com.gap.api.Service.OrderTypeAvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Abertura dos tipos de solicitação por curso. Fica sob {@code /courses/**}, então segue a regra de
 * cadastros: leitura para qualquer usuário com cadastro completo e escrita só para administrador.
 */
@RestController
@RequestMapping("/courses/{courseId}/order-types")
@RequiredArgsConstructor
public class OrderTypeController {

    private final OrderTypeAvailabilityService availabilityService;

    @GetMapping
    public ResponseEntity<BaseResponse<List<OrderTypeAvailabilityResponse>>> findAll(
            @PathVariable("courseId") Long courseId) {
        return ResponseEntity.ok(BaseResponse.success("Order types retrieved successfully.",
                availabilityService.findAll(courseId)));
    }

    @PutMapping("/{orderType}/availability")
    public ResponseEntity<BaseResponse<OrderTypeAvailabilityResponse>> updateAvailability(
            @AuthenticationPrincipal OidcUser authenticatedUser,
            @PathVariable("courseId") Long courseId,
            @PathVariable("orderType") Order.OrderType orderType,
            @Valid @RequestBody OrderTypeAvailabilityRequest request) {
        return ResponseEntity.ok(BaseResponse.success("Order type availability updated.",
                availabilityService.update(courseId, orderType, request.open(), authenticatedUser.getEmail())));
    }
}
