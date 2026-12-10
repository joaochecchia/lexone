package com.advocacychat.backend.repository;

import com.advocacychat.backend.model.ChatModel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChatRepository extends JpaRepository<ChatModel, Long> {
    boolean existsByIdAndCliente_Usuario_Id(Long chatId, Long usuarioId);
    boolean existsByIdAndEscritorio_Id(Long chatId, Long escritorioId);

    List<ChatModel> findAllByCliente_Id(Long id);
    List<ChatModel> findAllByEscritorio_Id(Long escritorioId);
}
