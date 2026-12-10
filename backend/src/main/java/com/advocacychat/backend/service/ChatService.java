package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.ChatDTO;
import com.advocacychat.backend.dto.MensagemAnexoDTO;
import com.advocacychat.backend.dto.MensagemDTO;
import com.advocacychat.backend.enums.TipoMensagem;
import com.advocacychat.backend.exceptions.BusinessRuleException;
import com.advocacychat.backend.exceptions.UnauthorizedRoleException;
import com.advocacychat.backend.mapper.ChatMapper;
import com.advocacychat.backend.model.ChatModel;
import com.advocacychat.backend.repository.ChatRepository;
import com.advocacychat.backend.request.MessageRequest;
import com.advocacychat.backend.response.ChatResponse;
import com.advocacychat.backend.response.GetAlllChatsResponse;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.response.MessageResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private static final Duration CLIENT_CHATS_TTL = Duration.ofMinutes(5);
    private static final Duration CHAT_ACCESS_TTL = Duration.ofMinutes(5);

    private final MensagensService mensagensService;
    private final ClienteService clienteService;
    private final ChatGPTService chatGPTService;
    private final ChatMapper chatMapper;
    private final ChatRepository chatRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final RedisCacheService cacheService;
    private final MensagemAnexoService mensagemAnexoService;
    private final AccessControlService accessControlService;

    public Optional<ChatDTO> registerChat(ChatDTO request) {
        ChatModel chatModel = chatMapper.dtoToModel(request);
        ChatModel novoChat = chatRepository.save(chatModel);
        ChatDTO chatDTO = chatMapper.modelToDto(novoChat);

        if (chatDTO.getClienteId() != null) {
            cacheService.delete(clientChatsKey(chatDTO.getClienteId()));
        }

        return Optional.of(chatDTO);
    }

    public void processarNovaMensagem(Long chatId, JWTUserData usuario, MessageRequest request) {
        processarNovaMensagemComAnexos(chatId, usuario, request.message(), List.of());
    }

    public MensagemDTO processarNovaMensagemComAnexos(
            Long chatId,
            JWTUserData usuario,
            String conteudo,
            List<MultipartFile> arquivos
    ) {
        validateChatAccess(usuario, chatId);

        ChatModel chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new RuntimeException("Chat não encontrado"));

        List<MensagemAnexoService.AnexoProcessado> anexosProcessados =
                mensagemAnexoService.processarEArmazenar(chatId, arquivos);
        if (anexosProcessados == null) {
            anexosProcessados = List.of();
        }

        String conteudoNormalizado = normalizarConteudo(conteudo);
        if (conteudoNormalizado.isBlank() && anexosProcessados.isEmpty()) {
            throw new BusinessRuleException("Envie uma mensagem ou pelo menos um anexo.", HttpStatus.BAD_REQUEST);
        }

        MensagemDTO mensagemUsuario = criarMensagemUsuario(chatId, usuario, conteudoNormalizado);
        mensagemUsuario.setAnaliseAnexos(mensagemAnexoService.montarAnalise(anexosProcessados));

        MensagemDTO mensagemSalva = mensagensService.registrarMensagem(mensagemUsuario);
        List<MensagemAnexoDTO> anexosSalvos = mensagemAnexoService.salvarMetadados(
                mensagemSalva != null ? mensagemSalva.getId() : null,
                anexosProcessados
        );
        if (anexosSalvos == null) {
            anexosSalvos = List.of();
        }

        if (mensagemSalva != null) {
            mensagemSalva.setAnexos(anexosSalvos);
        }

        messagingTemplate.convertAndSend(
                "/topics/chat/" + chatId,
                new MessageResponse(conteudoNormalizado)
        );

        if (conteudoNormalizado.isBlank() && !anexosSalvos.isEmpty()) {
            mensagensService.definirResumoUltimaMensagem(chatId, resumoAnexos(anexosSalvos));
        }

        if (deveResponderComIa(chat, usuario)) {
            processarMensagemGPT(chatId, usuario, mensagemSalva, conteudoNormalizado);
        }

        return mensagemSalva;
    }

    public ChatDTO toggleIa(Long chatId, JWTUserData usuario) {
        validateChatAccess(usuario, chatId);

        ChatModel chat = chatRepository.findById(chatId)
                .orElseThrow(() -> new RuntimeException("Chat não encontrado"));

        chat.setIaAtiva(!chat.isIaAtiva());
        ChatModel atualizado = chatRepository.save(chat);
        ChatDTO chatDTO = chatMapper.modelToDto(atualizado);

        if (chatDTO.getClienteId() != null) {
            cacheService.delete(clientChatsKey(chatDTO.getClienteId()));
        }

        return chatDTO;
    }

    private MensagemDTO criarMensagemUsuario(Long chatId, JWTUserData usuario, String conteudo) {
        MensagemDTO dto = new MensagemDTO();
        dto.setChatId(chatId);
        dto.setUsuarioId(usuario.id());
        dto.setTipo(TipoMensagem.USUARIO);
        dto.setConteudo(conteudo);
        return dto;
    }

    public List<ChatDTO> getAllChatsByClienteId(JWTUserData usuario, Long userId) {
        accessControlService.requireClienteUsuarioAccess(usuario, userId);
        Long clienteId = clienteService.findClienteByUserId(userId).clienteId();

        String cacheKey = clientChatsKey(clienteId);
        var cached = cacheService.getJson(cacheKey, new TypeReference<List<ChatDTO>>() {});
        if (cached.isPresent()) {
            return new ArrayList<>(cached.get());
        }

        List<ChatDTO> chats = chatRepository.findAllByCliente_Id(clienteId)
                .stream()
                .map(chatMapper::modelToDto)
                .collect(Collectors.toCollection(ArrayList::new));

        cacheService.setJson(cacheKey, chats, CLIENT_CHATS_TTL);
        return chats;
    }

    public List<ChatDTO> getChatsForAuthenticatedUser(JWTUserData usuario) {
        if ("ADMIN".equalsIgnoreCase(usuario.tipo())) {
            return chatRepository.findAll()
                    .stream()
                    .map(chatMapper::modelToDto)
                    .collect(Collectors.toCollection(ArrayList::new));
        }

        if ("CLIENTE".equalsIgnoreCase(usuario.tipo())) {
            return getAllChatsByClienteId(usuario, usuario.id());
        }

        Long escritorioId = accessControlService.requireManagedEscritorioId(usuario);
        return chatRepository.findAllByEscritorio_Id(escritorioId)
                .stream()
                .map(chatMapper::modelToDto)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public GetAlllChatsResponse getAllChats(JWTUserData usuario) {
        List<ChatModel> modelos = "ADMIN".equalsIgnoreCase(usuario.tipo())
                ? chatRepository.findAll()
                : chatRepository.findAllByEscritorio_Id(accessControlService.requireManagedEscritorioId(usuario));

        List<ChatResponse> chats = modelos
                .stream()
                .map(chat -> {
                    ChatDTO chatDTO = chatMapper.modelToDto(chat);
                    return new ChatResponse(
                            chatDTO,
                            chat.getCliente().getId(),
                            chat.getCliente().getUsuario().getId(),
                            chat.getCliente().getUsuario().getNome(),
                            mensagensService.buscarUltimaMensagemPorChatId(chat.getId()),
                            chat.isIaAtiva()
                    );
                })
                .sorted((a, b) -> Boolean.compare(a.iaAtiva(), b.iaAtiva()))
                .toList();

        return new GetAlllChatsResponse("Todos os chats encontrados com sucesso.", chats);
    }

    private void processarMensagemGPT(Long chatId, JWTUserData usuario, MensagemDTO mensagemAtual, String conteudoOriginal) {
        String conteudoParaIa = montarConteudoParaIa(mensagemAtual, conteudoOriginal);
        List<MensagemDTO> historico = mensagensService.buscarMensagensPorChatId(chatId)
                .stream()
                .filter(msg -> mensagemAtual == null || !Objects.equals(msg.getId(), mensagemAtual.getId()))
                .toList();

        chatGPTService.sendMessageToChatGPT(conteudoParaIa, historico)
                .filter(respostaGPT -> respostaGPT != null && !respostaGPT.isBlank())
                .switchIfEmpty(Mono.error(new IllegalStateException("OpenAI retornou uma resposta vazia.")))
                .subscribe(
                        respostaGPT -> registrarEPublicarMensagem(chatId, usuario.id(), TipoMensagem.GPT, respostaGPT),
                        erro -> {
                            log.warn("Erro ao processar resposta da IA no chat {}", chatId, erro);
                            registrarEPublicarMensagem(
                                    chatId,
                                    usuario.id(),
                                    TipoMensagem.SISTEMA,
                                    "Não foi possível gerar a resposta da IA agora. Tente novamente em instantes."
                            );
                        }
                );
    }

    private String montarConteudoParaIa(MensagemDTO mensagemAtual, String conteudoOriginal) {
        String conteudo = conteudoOriginal == null ? "" : conteudoOriginal.trim();
        String analise = mensagemAtual == null || mensagemAtual.getAnaliseAnexos() == null
                ? ""
                : mensagemAtual.getAnaliseAnexos().trim();

        if (analise.isBlank()) {
            return conteudo;
        }

        if (conteudo.isBlank()) {
            return "O usuário enviou anexos para análise.\n\nConteúdo extraído ou analisado dos anexos:\n" + analise;
        }

        return conteudo + "\n\nConteúdo extraído ou analisado dos anexos:\n" + analise;
    }

    private boolean deveResponderComIa(ChatModel chat, JWTUserData usuario) {
        return chat.isIaAtiva() && "CLIENTE".equalsIgnoreCase(usuario.tipo());
    }

    private void registrarEPublicarMensagem(Long chatId, Long usuarioId, TipoMensagem tipo, String conteudo) {
        MensagemDTO dto = new MensagemDTO();
        dto.setChatId(chatId);
        dto.setUsuarioId(usuarioId);
        dto.setTipo(tipo);
        dto.setConteudo(conteudo);

        mensagensService.registrarMensagem(dto);

        messagingTemplate.convertAndSend(
                "/topics/chat/" + chatId,
                new MessageResponse(conteudo)
        );
    }

    public void validateChatAccess(JWTUserData usuario, Long chatId) {
        String cacheKey = chatAccessKey(chatId, usuario.id());
        Optional<String> cachedAccess = cacheService.getString(cacheKey);
        if (cachedAccess.isPresent()) {
            if (!Boolean.parseBoolean(cachedAccess.get())) {
                throw new UnauthorizedRoleException("Usuário não autorizado a acessar este chat.");
            }
            return;
        }

        boolean autorizado = accessControlService.canAccessChat(usuario, chatId);
        cacheService.setString(cacheKey, Boolean.toString(autorizado), CHAT_ACCESS_TTL);
        if (!autorizado) {
            throw new UnauthorizedRoleException("Usuário não autorizado a acessar este chat.");
        }
    }

    private String clientChatsKey(Long clienteId) {
        return "cliente:" + clienteId + ":chats";
    }

    private String chatAccessKey(Long chatId, Long usuarioId) {
        return "chat:" + chatId + ":usuario:" + usuarioId + ":access";
    }

    private String normalizarConteudo(String conteudo) {
        return conteudo == null ? "" : conteudo.trim();
    }

    private String resumoAnexos(List<MensagemAnexoDTO> anexos) {
        if (anexos.size() == 1) {
            return "Anexo enviado: " + anexos.get(0).getNomeOriginal();
        }

        return anexos.size() + " anexos enviados";
    }
}
