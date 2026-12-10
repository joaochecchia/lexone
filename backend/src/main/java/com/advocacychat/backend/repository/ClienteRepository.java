package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.ClienteModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ClienteRepository extends JpaRepository<ClienteModel, Long> {
    Optional<ClienteModel> findByUsuario_Id(Long usuarioId);
    Optional<ClienteModel> findByUsuario_Email(String email);
    List<ClienteModel> findByEscritorio_Id(Long escritorioId);
    boolean existsByIdAndUsuario_Id(Long id, Long usuarioId);
    boolean existsByIdAndEscritorio_Id(Long id, Long escritorioId);
    boolean existsByCpf(String cpf);
    boolean existsByCpfAndIdNot(String cpf, Long id);
    boolean existsByTelefone(String telefone);
    boolean existsByTelefoneAndIdNot(String telefone, Long id);
}
