package com.advocacychat.backend.service;

import com.advocacychat.backend.exceptions.UnauthorizedRoleException;
import com.advocacychat.backend.dto.MensagemAnexoDTO;
import com.advocacychat.backend.dto.MensagemDTO;
import com.advocacychat.backend.exceptions.BusinessRuleException;
import com.advocacychat.backend.mapper.ChatMapper;
import com.advocacychat.backend.model.ChatModel;
import com.advocacychat.backend.repository.ChatRepository;
import com.advocacychat.backend.request.MessageRequest;
import com.advocacychat.backend.response.JWTUserData;
import com.advocacychat.backend.response.MessageResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock private MensagensService mensagensService;
    @Mock private ClienteService clienteService;
    @Mock private ChatGPTService chatGPTService;
    @Mock private ChatMapper chatMapper;
    @Mock private ChatRepository chatRepository;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private RedisCacheService cacheService;
    @Mock private MensagemAnexoService mensagemAnexoService;

    @InjectMocks
    private ChatService chatService;

    @BeforeEach
    void setupCache() {
        lenient().when(cacheService.getString(anyString())).thenReturn(Optional.empty());
        lenient().when(mensagemAnexoService.processarEArmazenar(anyLong(), anyList())).thenReturn(List.of());
        lenient().when(mensagemAnexoService.salvarMetadados(any(), anyList())).thenReturn(List.of());
    }

    private JWTUserData usuarioCom(String tipo) {
        return JWTUserData.builder().id(10L).email("u@test.com").name("U").tipo(tipo).build();
    }

    // ---- validateChatAccess ----

    @Test
    void devePermitirAcessoParaADMIN() {
        assertThatCode(() -> chatService.validateChatAccess(usuarioCom("ADMIN"), 1L))
                .doesNotThrowAnyException();
    }

    @Test
    void devePermitirAcessoParaDONO() {
        assertThatCode(() -> chatService.validateChatAccess(usuarioCom("DONO"), 1L))
                .doesNotThrowAnyException();
    }

    @Test
    void devePermitirAcessoParaADVOGADO() {
        assertThatCode(() -> chatService.validateChatAccess(usuarioCom("ADVOGADO"), 1L))
                .doesNotThrowAnyException();
    }

    @Test
    void devePermitirAcessoParaClienteQuandoChatPertenceAEle() {
        when(chatRepository.existsByIdAndCliente_Usuario_Id(1L, 10L)).thenReturn(true);

        assertThatCode(() -> chatService.validateChatAccess(usuarioCom("CLIENTE"), 1L))
                .doesNotThrowAnyException();

        verify(chatRepository).existsByIdAndCliente_Usuario_Id(1L, 10L);
    }

    @Test
    void devePermitirAcessoParaClienteQuandoCacheAutoriza() {
        when(cacheService.getString("chat:1:usuario:10:access")).thenReturn(Optional.of("true"));

        assertThatCode(() -> chatService.validateChatAccess(usuarioCom("CLIENTE"), 1L))
                .doesNotThrowAnyException();

        verify(chatRepository, never()).existsByIdAndCliente_Usuario_Id(anyLong(), anyLong());
    }

    @Test
    void deveLancarExcecaoParaClienteQuandoCacheNegaAcesso() {
        when(cacheService.getString("chat:1:usuario:10:access")).thenReturn(Optional.of("false"));

        assertThatThrownBy(() -> chatService.validateChatAccess(usuarioCom("CLIENTE"), 1L))
                .isInstanceOf(UnauthorizedRoleException.class)
                .hasMessageContaining("não autorizado");

        verify(chatRepository, never()).existsByIdAndCliente_Usuario_Id(anyLong(), anyLong());
    }

    @Test
    void deveLancarExcecaoParaClienteQuandoChatNaoPertenceAEle() {
        when(chatRepository.existsByIdAndCliente_Usuario_Id(1L, 10L)).thenReturn(false);

        assertThatThrownBy(() -> chatService.validateChatAccess(usuarioCom("CLIENTE"), 1L))
                .isInstanceOf(UnauthorizedRoleException.class)
                .hasMessageContaining("não autorizado");
    }

    @Test
    void deveLancarExcecaoParaTipoDesconhecido() {
        assertThatThrownBy(() -> chatService.validateChatAccess(usuarioCom("VISITANTE"), 1L))
                .isInstanceOf(UnauthorizedRoleException.class);
    }

    @Test
    void deveLancarExcecaoParaTipoVazio() {
        assertThatThrownBy(() -> chatService.validateChatAccess(usuarioCom(""), 1L))
                .isInstanceOf(UnauthorizedRoleException.class);
    }

    @Test
    void deveVerificarChatCorretoPorId() {
        Long chatId = 42L;
        when(chatRepository.existsByIdAndCliente_Usuario_Id(chatId, 10L)).thenReturn(true);

        chatService.validateChatAccess(usuarioCom("CLIENTE"), chatId);

        verify(chatRepository).existsByIdAndCliente_Usuario_Id(eq(chatId), eq(10L));
    }

    @Test
    void deveResponderComIaParaClienteQuandoChatEstaAtivo() {
        Long chatId = 1L;
        ChatModel chat = new ChatModel();
        chat.setId(chatId);
        chat.setIaAtiva(true);

        when(chatRepository.existsByIdAndCliente_Usuario_Id(chatId, 10L)).thenReturn(true);
        when(chatRepository.findById(chatId)).thenReturn(Optional.of(chat));
        when(mensagensService.buscarMensagensPorChatId(chatId)).thenReturn(List.of());
        when(chatGPTService.sendMessageToChatGPT(eq("Ola"), anyList()))
                .thenReturn(Mono.just("Resposta da IA"));

        chatService.processarNovaMensagem(
                chatId,
                usuarioCom("CLIENTE"),
                new MessageRequest("Ola", chatId, false)
        );

        verify(chatGPTService).sendMessageToChatGPT(eq("Ola"), anyList());
        verify(mensagensService, times(2)).registrarMensagem(any());
        verify(messagingTemplate, times(2)).convertAndSend(eq("/topics/chat/" + chatId), any(MessageResponse.class));
    }

    @Test
    void naoDeveResponderComIaQuandoChatEstaDesativado() {
        Long chatId = 1L;
        ChatModel chat = new ChatModel();
        chat.setId(chatId);
        chat.setIaAtiva(false);

        when(chatRepository.existsByIdAndCliente_Usuario_Id(chatId, 10L)).thenReturn(true);
        when(chatRepository.findById(chatId)).thenReturn(Optional.of(chat));

        chatService.processarNovaMensagem(
                chatId,
                usuarioCom("CLIENTE"),
                new MessageRequest("Ola", chatId, true)
        );

        verify(chatGPTService, never()).sendMessageToChatGPT(anyString(), anyList());
        verify(mensagensService).registrarMensagem(any());
        verify(messagingTemplate).convertAndSend(eq("/topics/chat/" + chatId), any(MessageResponse.class));
    }

    @Test
    void devePermitirMensagemSomenteComAnexo() {
        Long chatId = 1L;
        ChatModel chat = new ChatModel();
        chat.setId(chatId);
        chat.setIaAtiva(false);

        var anexoProcessado = new MensagemAnexoService.AnexoProcessado(
                "documento.pdf",
                "chats/1/documento.pdf",
                "application/pdf",
                120L,
                "Arquivo documento.pdf:\nTexto extraido"
        );

        MensagemDTO mensagemSalva = new MensagemDTO();
        mensagemSalva.setId(99L);
        mensagemSalva.setChatId(chatId);

        MensagemAnexoDTO anexoSalvo = new MensagemAnexoDTO();
        anexoSalvo.setId(7L);
        anexoSalvo.setNomeOriginal("documento.pdf");

        when(chatRepository.existsByIdAndCliente_Usuario_Id(chatId, 10L)).thenReturn(true);
        when(chatRepository.findById(chatId)).thenReturn(Optional.of(chat));
        when(mensagemAnexoService.processarEArmazenar(eq(chatId), anyList())).thenReturn(List.of(anexoProcessado));
        when(mensagemAnexoService.montarAnalise(List.of(anexoProcessado))).thenReturn(anexoProcessado.analise());
        when(mensagensService.registrarMensagem(any())).thenReturn(mensagemSalva);
        when(mensagemAnexoService.salvarMetadados(99L, List.of(anexoProcessado))).thenReturn(List.of(anexoSalvo));

        MensagemDTO resultado = chatService.processarNovaMensagemComAnexos(
                chatId,
                usuarioCom("CLIENTE"),
                "   ",
                List.of()
        );

        assertThat(resultado.getAnexos()).containsExactly(anexoSalvo);
        verify(mensagensService).definirResumoUltimaMensagem(chatId, "Anexo enviado: documento.pdf");
        verify(messagingTemplate).convertAndSend(eq("/topics/chat/" + chatId), any(MessageResponse.class));
        verify(chatGPTService, never()).sendMessageToChatGPT(anyString(), anyList());
    }

    @Test
    void deveRejeitarMensagemSemTextoESemAnexo() {
        Long chatId = 1L;
        ChatModel chat = new ChatModel();
        chat.setId(chatId);

        when(chatRepository.existsByIdAndCliente_Usuario_Id(chatId, 10L)).thenReturn(true);
        when(chatRepository.findById(chatId)).thenReturn(Optional.of(chat));
        when(mensagemAnexoService.processarEArmazenar(eq(chatId), anyList())).thenReturn(List.of());

        assertThatThrownBy(() -> chatService.processarNovaMensagemComAnexos(
                chatId,
                usuarioCom("CLIENTE"),
                "   ",
                List.of()
        )).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("mensagem ou pelo menos um anexo");

        verify(mensagensService, never()).registrarMensagem(any());
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(MessageResponse.class));
    }
}
