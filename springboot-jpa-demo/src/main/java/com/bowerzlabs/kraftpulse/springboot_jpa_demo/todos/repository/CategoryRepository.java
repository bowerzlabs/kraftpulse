package com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.repository;

import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryProgress;
import com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    Optional<Category> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    List<Category> findAllByOrderByNameAsc();

    /** JPQL aggregate with a constructor expression and a left join. */
    @Query("""
            select new com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.dtos.CategoryProgress(
                c.name,
                count(t),
                coalesce(sum(case when t.status = com.bowerzlabs.kraftpulse.springboot_jpa_demo.todos.entity.TodoStatus.DONE
                                  then 1L else 0L end), 0L))
            from Category c left join c.todos t
            group by c.id, c.name
            order by c.name
            """)
    List<CategoryProgress> findProgress();
}