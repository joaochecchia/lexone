package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.PlanoModel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlanoRepository extends JpaRepository<PlanoModel, Long> {
    Optional<PlanoModel> findByNomeAndCiclo(String nome, String ciclo);
    boolean existsByNomeAndCiclo(String nome, String ciclo);
}
