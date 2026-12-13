package com.sebo.caixavoz.persistence;

import com.sebo.caixavoz.despesa.CategoriaDespesa;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DespesaJpaRepository extends JpaRepository<DespesaEntity, String> {
    Optional<DespesaEntity> findByRequestKey(String requestKey);
    List<DespesaEntity> findAllByOrderByCreatedAtDesc();
    List<DespesaEntity> findByCategoryOrderByCreatedAtDesc(CategoriaDespesa category);
}
