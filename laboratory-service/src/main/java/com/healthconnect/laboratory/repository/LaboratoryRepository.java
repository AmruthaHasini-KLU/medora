package com.healthconnect.laboratory.repository;

import com.healthconnect.laboratory.entity.Laboratory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LaboratoryRepository extends JpaRepository<Laboratory, Long> {}
