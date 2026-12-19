package com.gap.api.Service.Interface;

import com.gap.api.Model.DTO.AnnexUploadRequest;
import com.gap.api.Model.DTO.AnnexUploadResponse;
import com.gap.api.Model.DTO.OrderRequest;
import com.gap.api.Model.DTO.OrderResponse;
import com.gap.api.Model.DTO.ApprovalDecisionRequest;

import java.util.List;

public interface IOrderService {
    OrderResponse create(OrderRequest request, String authenticatedEmail);
    AnnexUploadResponse generateAnnexUploadUrl(AnnexUploadRequest request, String authenticatedEmail);
    OrderResponse cancel(Long orderId, String authenticatedEmail);
    OrderResponse decideStage(Long orderId, Long stageId, ApprovalDecisionRequest request, String authenticatedEmail);
    OrderResponse complete(Long orderId, String authenticatedEmail);
    List<OrderResponse> findAll(String scope, String status, String authenticatedEmail, boolean administrator);
    OrderResponse findById(Long orderId, String authenticatedEmail, boolean administrator);
}
