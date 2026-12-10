package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.MensagemDTO;
import com.advocacychat.backend.mapper.MensagemMapper;
import com.advocacychat.backend.model.MensagemModel;
import com.advocacychat.backend.repository.MensagensRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MensagensService {

    private static final String EMPTY_LAST_MESSAGE = "__EMPTY_LAST_MESSAGE__";
    private static final Duration LAST_MESSAGE_TTL = Duration.ofHours(6);
    private static final Duration EMPTY_LAST_MESSAGE_TTL = Duration.ofMinutes(1);
    private static final Duration RECENT_MESSAGES_PAGE_TTL = Duration.ofSeconds(30);
    private static final Duration OLD_MESSAGES_PAGE_TTL = Duration.ofMinutes(5);
    private static final Duration MESSAGE_PAGES_INDEX_TTL = Duration.ofMinutes(10);

    private final MensagemMapper mensagemMapper;
    private final MensagensRepository mensagensRepository;
    private final RedisCacheService cacheService;

    public MensagemDTO registrarMensagem(MensagemDTO request) {
        MensagemModel mensagemModel = mensagemMapper.dtoToModel(request);
        MensagemModel mensagemSalva = mensagensRepository.save(mensagemModel);

        Long chatId = mensagemSalva.getChat() != null ? mensagemSalva.getChat().getId() : request.getChatId();
        if (chatId == null) {
            return mensagemMapper.modelToDto(mensagemSalva);
        }

        if (mensagemSalva.getConteudo() == null) {
            cacheService.delete(lastMessageKey(chatId));
        } else {
            cacheService.setString(lastMessageKey(chatId), mensagemSalva.getConteudo(), LAST_MESSAGE_TTL);
        }

        cacheService.deleteTrackedKeys(messagePagesIndexKey(chatId));

        return mensagemMapper.modelToDto(mensagemSalva);
    }

    public void definirResumoUltimaMensagem(Long chatId, String resumo) {
        if (chatId == null) {
            return;
        }

        if (resumo == null || resumo.isBlank()) {
            cacheService.delete(lastMessageKey(chatId));
            return;
        }

        cacheService.setString(lastMessageKey(chatId), resumo, LAST_MESSAGE_TTL);
    }

    public List<MensagemDTO> buscarMensagensPorChatId(Long chatId) {
        return mensagensRepository.findAllByChat_Id(chatId)
                .orElse(List.of())
                .stream()
                .map(mensagemMapper::modelToDto)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public List<MensagemDTO> buscarUltimasMensagensPorChat(Long chatId, int page) {
        String cacheKey = messagesPageKey(chatId, page);
        var cached = cacheService.getJson(cacheKey, new TypeReference<List<MensagemDTO>>() {});
        if (cached.isPresent()) {
            return cached.get();
        }

        PageRequest pageable = PageRequest.of(
                page,
                30,
                Sort.by(Sort.Direction.DESC, "id")
        );

        Page<MensagemModel> mensagensPage = mensagensRepository.findByChat_Id(chatId, pageable);

        List<MensagemModel> mensagens = new ArrayList<>(mensagensPage.getContent());
        Collections.reverse(mensagens);

        List<MensagemDTO> resultado = mensagens.stream()
                .map(mensagemMapper::modelToDto)
                .collect(Collectors.toList());

        Duration ttl = page == 0 ? RECENT_MESSAGES_PAGE_TTL : OLD_MESSAGES_PAGE_TTL;
        cacheService.setJson(cacheKey, resultado, ttl);
        cacheService.rememberKey(messagePagesIndexKey(chatId), cacheKey, MESSAGE_PAGES_INDEX_TTL);

        return resultado;
    }

    public String buscarUltimaMensagemPorChatId(Long chatId) {
        String cacheKey = lastMessageKey(chatId);
        var cached = cacheService.getString(cacheKey);
        if (cached.isPresent()) {
            return EMPTY_LAST_MESSAGE.equals(cached.get()) ? null : cached.get();
        }

        String ultimaMensagem = mensagensRepository
                .findFirstByChat_IdOrderByIdDesc(chatId)
                .map(MensagemModel::getConteudo)
                .orElse(null);

        if (ultimaMensagem == null) {
            cacheService.setString(cacheKey, EMPTY_LAST_MESSAGE, EMPTY_LAST_MESSAGE_TTL);
        } else {
            cacheService.setString(cacheKey, ultimaMensagem, LAST_MESSAGE_TTL);
        }

        return ultimaMensagem;
    }

    private String lastMessageKey(Long chatId) {
        return "chat:" + chatId + ":ultima-mensagem";
    }

    private String messagesPageKey(Long chatId, int page) {
        return "chat:" + chatId + ":mensagens:page:" + page;
    }

    private String messagePagesIndexKey(Long chatId) {
        return "chat:" + chatId + ":mensagens:pages";
    }
}
