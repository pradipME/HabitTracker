package com.habitflow.habitflow.repository;

import com.habitflow.habitflow.entity.CustomCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomCategoryRepository extends JpaRepository<CustomCategory, UUID> {

    Optional<CustomCategory> findByIdAndUserId(UUID id, UUID userId);

    List<CustomCategory> findAllByUserIdOrderByNameAsc(UUID userId);

    boolean existsByUserIdAndNameIgnoreCase(UUID userId, String name);

    boolean existsByUserIdAndNameIgnoreCaseAndIdNot(UUID userId, String name, UUID id);
}
