package com.gap.api.Repository;

import com.gap.api.Model.Entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface UserRepository extends JpaRepository<User,Long> {

    Optional<User> findByEmail(String email);

    List<User> findAllByOrgUnits_Id(Long orgUnitId);

    @Query("select case when count(u) > 0 then true else false end from User u " +
            "where u.email = :email and u.registrationNumber is not null " +
            "and trim(u.registrationNumber) <> '' and u.course is not null")
    boolean isCadasterCompleted(@Param("email") String email);

}
