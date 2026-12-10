package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.DonoModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DonoRepository extends JpaRepository<DonoModel, Long> {
    Optional<DonoModel> findByUsuario_Id(Long usuarioId);
    Optional<DonoModel> findByUsuario_Email(String email);
    boolean existsByIdAndUsuario_Id(Long id, Long usuarioId);
    boolean existsByIdAndEscritorio_Id(Long id, Long escritorioId);

    boolean existsByTelefoneAndIdNot(String telefone, Long id);
}
