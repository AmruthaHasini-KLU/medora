package com.healthconnect.pharmacy.repository;

import com.healthconnect.pharmacy.entity.Dispensation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DispensationRepository extends JpaRepository<Dispensation, Long> {

    List<Dispensation> findAllByOrderByDispensedAtDesc();
}
