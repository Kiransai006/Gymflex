package com.gymflex.gym;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DistrictRepository extends JpaRepository<District, Long> {
    Optional<District> findByStateAndName(State state, String name);
}
