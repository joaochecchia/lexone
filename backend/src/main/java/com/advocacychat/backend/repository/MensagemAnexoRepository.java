package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.MensagemAnexoModel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MensagemAnexoRepository extends JpaRepository<MensagemAnexoModel, Long> {
    List<MensagemAnexoModel> findAllByMensagem_Id(Long mensagemId);

    @Override
    @EntityGraph(attributePaths = {"mensagem", "mensagem.chat"})
    Optional<MensagemAnexoModel> findById(Long id);
}
