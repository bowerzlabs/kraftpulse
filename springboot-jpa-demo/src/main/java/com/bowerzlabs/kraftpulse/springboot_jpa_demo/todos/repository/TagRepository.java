package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, Long> {

    Optional<Tag> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    List<Tag> findByNameIn(Collection<String> names);

    List<Tag> findAllByOrderByNameAsc();
}