package com.infraresolve.repository;

import com.infraresolve.entity.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByActiveTrue();

    List<Category> findByActiveTrueOrderByNameAsc();

    List<Category> findByDepartmentId(Long departmentId);
}
