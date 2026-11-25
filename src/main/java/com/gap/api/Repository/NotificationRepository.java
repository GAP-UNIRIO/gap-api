package com.gap.api.Repository;

import com.gap.api.Model.Entity.Notification;
import com.gap.api.Model.Entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("select distinct user from User user join user.orgUnits unit where unit.id = :orgUnitId")
    List<User> findUsersByOrgUnitId(@Param("orgUnitId") Long orgUnitId);
}
