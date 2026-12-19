package com.gap.api.Repository;

import com.gap.api.Model.Entity.OrderSensitiveData;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderSensitiveDataRepository extends JpaRepository<OrderSensitiveData, Long> { }
