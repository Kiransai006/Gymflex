package com.gymflex.gym;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GymRepository extends JpaRepository<Gym, UUID> {
    List<Gym> findByStatusAndCityEnabledTrue(GymStatus status);
    List<Gym> findByStatusAndCitySlugAndCityEnabledTrue(GymStatus status, String slug);
    List<Gym> findByOwnerIdOrderByName(UUID ownerId);
    List<Gym> findByStatusOrderByName(GymStatus status);
}
