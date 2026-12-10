package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.MensagemDTO;
import com.advocacychat.backend.enums.TipoMensagem;
import com.advocacychat.backend.request.ChatGptMessageRequest;
import com.advocacychat.backend.request.ChatGptRequest;
import com.advocacychat.backend.request.ChatGptToolRequest;
import com.advocacychat.backend.response.ChatGptResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ChatGPTService {

    @Value("${openai.api.key}")
    private String apiKey;

    @Value("${openai.api.url:https://api.openai.com/v1/responses}")
    private String openAiResponsesUrl;

    private final WebClient.Builder webClientBuilder;

    private static final String SYSTEM_PROMPT =
                    "Você é um assistente especializado em leis trabalhistas brasileiras. " +
                    "Responda sempre em texto corrido, de forma direta, clara e sucinta. " +
                    "Use a busca na internet quando a pergunta depender de informação atual, " +
                    "Não quero que coloque fontes, apenas o conteudo pesquisado," +
                    "legislação recente, valores, prazos, notícias, decisões. " +
                    "Caso a resposta exiga valores ou palavras em especifico, quero que esses valores ou palavras fiquem bem destacados na resposta," +
                    "Data e hora atual: " + LocalDateTime.now();

    public Mono<String> sendMessageToChatGPT(String message, List<MensagemDTO> historico) {
        if (apiKey == null || apiKey.isBlank()) {
            return Mono.error(new IllegalStateException("OPENAI_API_KEY não configurada."));
        }

        WebClient client = webClientBuilder.build();

        List<ChatGptMessageRequest> mensagens = new ArrayList<>();

        if (historico != null && !historico.isEmpty()) {
            for (MensagemDTO msg : historico) {
                String conteudo = montarConteudoParaIa(msg);
                if (conteudo == null || conteudo.isBlank()) {
                    continue;
                }
                if (msg.getTipo() == TipoMensagem.SISTEMA) {
                    continue;
                }

                String role = mapearRole(msg);
                mensagens.add(new ChatGptMessageRequest(role, conteudo));
            }
        }

        mensagens.add(new ChatGptMessageRequest("user", message));

        ChatGptRequest request = new ChatGptRequest(
                "gpt-4.1-mini",
                SYSTEM_PROMPT + LocalDateTime.now(),
                mensagens,
                List.of(new ChatGptToolRequest("web_search", "low")),
                "auto"
        );

        return client.post()
                .uri(openAiResponsesUrl)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .bodyValue(request)
                .retrieve()
                .onStatus(
                        HttpStatusCode::isError,
                        response -> response.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .map(body -> new IllegalStateException(
                                        "OpenAI retornou HTTP " + response.statusCode().value() + ": " + resumirErro(body)
                                ))
                )
                .bodyToMono(ChatGptResponse.class)
                .map(this::extrairTextoResposta)
                .flatMap(texto -> {
                    if (texto == null || texto.isBlank()) {
                        return Mono.error(new IllegalStateException("OpenAI retornou uma resposta vazia."));
                    }
                    return Mono.just(texto);
                });
    }

    public Mono<String> analisarImagem(String nomeArquivo, String mimeType, byte[] bytes) {
        if (apiKey == null || apiKey.isBlank()) {
            return Mono.error(new IllegalStateException("OPENAI_API_KEY não configurada."));
        }

        WebClient client = webClientBuilder.build();
        String dataUrl = "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(bytes);

        List<Map<String, String>> conteudo = List.of(
                Map.of(
                        "type", "input_text",
                        "text", "Analise esta imagem enviada em um atendimento jurídico trabalhista. " +
                                "Descreva objetivamente o conteúdo visível, textos legíveis, datas, valores, nomes de documentos e qualquer elemento relevante. " +
                                "Não invente informações ilegíveis. Arquivo: " + nomeArquivo
                ),
                Map.of(
                        "type", "input_image",
                        "image_url", dataUrl
                )
        );

        ChatGptRequest request = new ChatGptRequest(
                "gpt-4.1-mini",
                "Você analisa imagens anexadas a conversas jurídicas trabalhistas brasileiras.",
                List.of(new ChatGptMessageRequest("user", conteudo)),
                null,
                null
        );

        return client.post()
                .uri(openAiResponsesUrl)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .bodyValue(request)
                .retrieve()
                .onStatus(
                        HttpStatusCode::isError,
                        response -> response.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .map(body -> new IllegalStateException(
                                        "OpenAI retornou HTTP " + response.statusCode().value() + ": " + resumirErro(body)
                                ))
                )
                .bodyToMono(ChatGptResponse.class)
                .map(this::extrairTextoResposta)
                .flatMap(texto -> {
                    if (texto == null || texto.isBlank()) {
                        return Mono.error(new IllegalStateException("OpenAI retornou uma análise de imagem vazia."));
                    }
                    return Mono.just(texto);
                });
    }

    private String mapearRole(MensagemDTO msg) {
        if (msg.getTipo() == TipoMensagem.GPT) {
            return "assistant";
        }

        return "user";
    }

    private String montarConteudoParaIa(MensagemDTO msg) {
        String conteudo = msg.getConteudo() == null ? "" : msg.getConteudo().trim();
        String analise = msg.getAnaliseAnexos() == null ? "" : msg.getAnaliseAnexos().trim();

        if (analise.isBlank()) {
            return conteudo;
        }

        if (conteudo.isBlank()) {
            return "O usuário enviou anexos para análise.\n\nConteúdo extraído ou analisado dos anexos:\n" + analise;
        }

        return conteudo + "\n\nConteúdo extraído ou analisado dos anexos:\n" + analise;
    }

    private String extrairTextoResposta(ChatGptResponse response) {
        if (response == null) {
            return "";
        }

        if (response.output() == null || response.output().isEmpty()) {
            return response.outputText() != null ? response.outputText().trim() : "";
        }

        List<String> partes = new ArrayList<>();
        Map<String, String> fontes = new LinkedHashMap<>();
        for (ChatGptResponse.Output output : response.output()) {
            if (output == null || output.content() == null) {
                continue;
            }

            for (ChatGptResponse.Content content : output.content()) {
                if (content != null && content.text() != null && !content.text().isBlank()) {
                    partes.add(content.text().trim());
                }
                if (content == null || content.annotations() == null) {
                    continue;
                }
                for (ChatGptResponse.Annotation annotation : content.annotations()) {
                    if (annotation == null || annotation.url() == null || annotation.url().isBlank()) {
                        continue;
                    }
                    fontes.putIfAbsent(annotation.url(), annotation.title());
                }
            }
        }

        String texto = response.outputText() != null && !response.outputText().isBlank()
                ? response.outputText().trim()
                : String.join("\n\n", partes);
        if (fontes.isEmpty()) {
            return texto;
        }

        List<String> linhasFontes = new ArrayList<>();
        fontes.forEach((url, titulo) -> {
            if (titulo == null || titulo.isBlank()) {
                linhasFontes.add("- " + url);
                return;
            }
            linhasFontes.add("- " + titulo + ": " + url);
        });

        return texto + "\n\nFontes:\n" + String.join("\n", linhasFontes);
    }

    private String resumirErro(String body) {
        if (body == null || body.isBlank()) {
            return "sem detalhes";
        }

        String normalizado = body.replaceAll("\\s+", " ").trim();
        return normalizado.length() <= 500 ? normalizado : normalizado.substring(0, 500);
    }
}
