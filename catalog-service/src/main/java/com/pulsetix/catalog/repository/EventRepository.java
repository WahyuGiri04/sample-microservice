package com.pulsetix.catalog.repository;

import com.pulsetix.catalog.domain.EventEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<EventEntity, UUID> {

    @EntityGraph(attributePaths = "tiers")
    Optional<EventEntity> findWithTiersById(UUID id);

    @EntityGraph(attributePaths = "tiers")
    List<EventEntity> findAllByOrderByEventDateAsc();
}
