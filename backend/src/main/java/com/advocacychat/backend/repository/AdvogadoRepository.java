package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.AdvogadoModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdvogadoRepository extends JpaRepository<AdvogadoModel, Long> {
    Optional<AdvogadoModel> findByUsuario_Id(Long usuarioId);
    Optional<AdvogadoModel> findByUsuario_Email(String email);
    List<AdvogadoModel> findByEscritorio_Id(Long escritorioId);
    boolean existsByIdAndUsuario_Id(Long id, Long usuarioId);
    boolean existsByIdAndEscritorio_Id(Long id, Long escritorioId);
    boolean existsByOab(String oab);
    boolean existsByOabAndIdNot(String oab, Long id);
    boolean existsByTelefone(String telefone);
    boolean existsByTelefoneAndIdNot(String telefone, Long id);
}
