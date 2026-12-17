package com.gymflex.payment;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommissionRepository extends JpaRepository<CommissionSetting, Long> {
    Optional<CommissionSetting> findTopByOrderByIdDesc();
}
