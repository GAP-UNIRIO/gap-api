package com.gap.api.Model.DTO;

import java.time.ZonedDateTime;
import java.util.Map;

public record OrderSensitiveDataResponse(Long orderId, Map<String, Object> data, ZonedDateTime createdAt) { }
