package com.advocacychat.backend.service;

import com.advocacychat.backend.dto.ClienteDTO;
import com.advocacychat.backend.enums.Role;
import com.advocacychat.backend.enums.StatusAssinatura;
import com.advocacychat.backend.exceptions.PagamentoException;
import com.advocacychat.backend.model.AssinaturaModel;
import com.advocacychat.backend.repository.AssinaturaRepository;
import com.advocacychat.backend.repository.ClienteRepository;
import com.advocacychat.backend.repository.UsuarioRepository;
import com.advocacychat.backend.request.PagamentoIniciarRequest;
import com.advocacychat.backend.request.UsuarioRequest;
import com.advocacychat.backend.response.PagamentoIniciarResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class PagamentoService {

    @Value("${pagarme.api.key}")
    private String pagarmeApiKey;

    private final WebClient.Builder webClientBuilder;
    private final RedisTemplate<String, Object> redisTemplate;
    private final UsuarioService usuarioService;
    private final PlanoService planoService;
    private final AssinaturaRepository assinaturaRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final ObjectMapper objectMapper;

    private static final String PAGARME_BASE_URL = "https://api.pagar.me/core/v5";
    private static final String REDIS_PREFIX = "pag_pendente:";
    private static final String REDIS_DONE_SUFFIX = ":done";

    // ──────────────────────────────────────────────────────────────
    // PIX — cria order avulsa (pagar.me não suporta PIX em planos)
    // ──────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    public PagamentoIniciarResponse criarPix(PagamentoIniciarRequest request) {
        validarDadosBasicos(request);
        validarUnicidade(request);
        int amount = planoService.getValor(request.plano(), request.ciclo());

        Map<String, Object> item = new HashMap<>();
        item.put("amount", amount);
        item.put("description", "Plano " + request.plano() + " - Advocacia Chat");
        item.put("quantity", 1);
        item.put("code", "PLANO-" + request.plano().toUpperCase().replaceAll("\\s+", "-") + "-" + request.ciclo().toUpperCase());

        Map<String, Object> pix = new HashMap<>();
        pix.put("expires_in", 900);

        Map<String, Object> payment = new HashMap<>();
        payment.put("payment_method", "pix");
        payment.put("pix", pix);
        payment.put("amount", amount);

        Map<String, Object> body = new HashMap<>();
        body.put("items", List.of(item));
        body.put("customer", buildCustomer(request));
        body.put("payments", List.of(payment));

        Map<String, Object> response = pagarmeClient()
                .post().uri("/orders")
                .headers(headers -> addIdempotencyHeader(headers, request.idempotencyKey()))
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> res.bodyToMono(String.class)
                        .flatMap(b -> Mono.error(criarPagamentoException(
                                res.statusCode(),
                                b,
                                "Não foi possível gerar o PIX. Verifique seus dados e tente novamente."
                        ))))
                .bodyToMono(Map.class).block();

        if (response == null) {
            throw erroPagamentoIndisponivel("Não foi possível gerar o PIX. Tente novamente em instantes.");
        }

        String orderId = (String) response.get("id");
        String chargeId = null;
        String qrCode = null;
        String qrCodeUrl = null;

        List<Map<String, Object>> charges = (List<Map<String, Object>>) response.get("charges");
        if (charges != null && !charges.isEmpty()) {
            chargeId = (String) charges.get(0).get("id");
            Map<String, Object> lastTx = (Map<String, Object>) charges.get(0).get("last_transaction");
            if (lastTx != null) {
                qrCode = (String) lastTx.get("qr_code");
                qrCodeUrl = (String) lastTx.get("qr_code_url");
            }
        }

        redisTemplate.opsForValue().set(REDIS_PREFIX + orderId, request, 20, TimeUnit.MINUTES);
        if (chargeId != null) {
            redisTemplate.opsForValue().set("charge_order:" + chargeId, orderId, 20, TimeUnit.MINUTES);
        }

        return new PagamentoIniciarResponse(orderId, chargeId, "pending", qrCode, qrCodeUrl);
    }

    // ──────────────────────────────────────────────────────────────
    // DÉBITO — cria order avulsa (débito não suporta subscription sem 3DS)
    // ──────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    @Transactional
    public PagamentoIniciarResponse criarDebito(PagamentoIniciarRequest request) {
        validarDadosBasicos(request);
        validarUnicidade(request);
        validarDadosCartao(request);
        int amount = planoService.getValor(request.plano(), request.ciclo());

        Map<String, Object> debitCard = new HashMap<>();
        debitCard.put("card", buildCardData(request));
        debitCard.put("installments", 1);

        Map<String, Object> payment = new HashMap<>();
        payment.put("payment_method", "debit_card");
        payment.put("debit_card", debitCard);
        payment.put("amount", amount);

        Map<String, Object> item = new HashMap<>();
        item.put("amount", amount);
        item.put("description", "Plano " + request.plano() + " - Advocacia Chat");
        item.put("quantity", 1);
        item.put("code", "PLANO-" + request.plano().toUpperCase().replaceAll("\\s+", "-") + "-" + request.ciclo().toUpperCase());

        Map<String, Object> body = new HashMap<>();
        body.put("items", List.of(item));
        body.put("customer", buildCustomer(request));
        body.put("payments", List.of(payment));

        Map<String, Object> response = pagarmeClient()
                .post().uri("/orders")
                .headers(headers -> addIdempotencyHeader(headers, request.idempotencyKey()))
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> res.bodyToMono(String.class)
                        .flatMap(b -> Mono.error(criarPagamentoException(
                                res.statusCode(),
                                b,
                                "Pagamento débito não aprovado. Verifique os dados do cartão e tente novamente."
                        ))))
                .bodyToMono(Map.class).block();

        if (response == null) {
            throw erroPagamentoIndisponivel("Não foi possível processar o cartão de débito. Tente novamente em instantes.");
        }

        String orderId = (String) response.get("id");
        String status = (String) response.get("status");

        log.info("Pagar.me debit order response: id={}, status={}", orderId, status);

        String chargeStatus = null;
        List<Map<String, Object>> charges = (List<Map<String, Object>>) response.get("charges");
        if (charges != null && !charges.isEmpty()) {
            chargeStatus = (String) charges.get(0).get("status");
        }

        String effectiveStatus = firstNonBlank(chargeStatus, status);

        if ("paid".equals(normalizarStatus(effectiveStatus))) {
            criarContaCliente(request, orderId);
            return new PagamentoIniciarResponse(orderId, null, "active", null, null);
        } else if (isStatusPendente(effectiveStatus)) {
            redisTemplate.opsForValue().set(REDIS_PREFIX + orderId, request, 20, TimeUnit.MINUTES);
            String chargeId = charges != null && !charges.isEmpty() ? (String) charges.get(0).get("id") : null;
            if (chargeId != null) {
                redisTemplate.opsForValue().set("charge_order:" + chargeId, orderId, 20, TimeUnit.MINUTES);
            }
            return new PagamentoIniciarResponse(orderId, chargeId, effectiveStatus, null, null,
                    "Débito em análise. Aguardando confirmação.", "payment_pending");
        } else {
            try {
                log.error("Pagar.me debit order failed. id={}, status={}, response={}",
                        orderId, status, objectMapper.writeValueAsString(response));
            } catch (Exception ignored) {}
            MotivoPagamento motivo = extrairMotivoPagamento(
                    response,
                    "Pagamento débito recusado. Verifique os dados do cartão e tente novamente."
            );
            throw new PagamentoException(motivo.message(), motivo.code(), motivo.details(), HttpStatus.PAYMENT_REQUIRED);
        }
    }

    // ──────────────────────────────────────────────────────────────
    // CARTÃO DE CRÉDITO — cria subscription (primeiro débito é imediato)
    // ──────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    @Transactional
    public PagamentoIniciarResponse criarCartao(PagamentoIniciarRequest request) {
        validarDadosBasicos(request);
        validarUnicidade(request);
        validarDadosCartao(request);
        String planId = planoService.getPlanId(request.plano(), request.ciclo());

        Map<String, Object> body = new HashMap<>();
        body.put("plan_id", planId);
        body.put("payment_method", request.metodo()); // "credit_card" ou "debit_card"
        body.put("customer", buildCustomer(request));
        body.put("card", buildCardData(request));

        Map<String, Object> response = pagarmeClient()
                .post().uri("/subscriptions")
                .headers(headers -> addIdempotencyHeader(headers, request.idempotencyKey()))
                .bodyValue(body)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> res.bodyToMono(String.class)
                        .flatMap(b -> Mono.error(criarPagamentoException(
                                res.statusCode(),
                                b,
                                "Pagamento não aprovado. Verifique os dados do cartão e tente novamente."
                        ))))
                .bodyToMono(Map.class).block();

        if (response == null) {
            throw erroPagamentoIndisponivel("Não foi possível processar o cartão. Tente novamente em instantes.");
        }

        String subscriptionId = (String) response.get("id");
        String status = (String) response.get("status");

        log.info("Pagar.me subscription response: id={}, status={}, plano={}, ciclo={}",
                subscriptionId, status, request.plano(), request.ciclo());

        if ("active".equals(normalizarStatus(status))) {
            criarContaCliente(request, subscriptionId);
        } else if (isStatusPendente(status) && subscriptionId != null && !subscriptionId.isBlank()) {
            redisTemplate.opsForValue().set(REDIS_PREFIX + subscriptionId, request, 20, TimeUnit.MINUTES);
            return new PagamentoIniciarResponse(
                    subscriptionId,
                    null,
                    status,
                    null,
                    null,
                    "Cartão verificado pelo banco. Aguardando confirmação da primeira cobrança pela Pagar.me.",
                    "payment_pending"
            );
        } else {
            try {
                log.error("Pagar.me subscription failed. id={}, status={}, response={}",
                        subscriptionId, status, objectMapper.writeValueAsString(response));
            } catch (Exception ignored) {}
            MotivoPagamento motivo = extrairMotivoPagamento(
                    response,
                    "A Pagar.me não ativou a assinatura e não informou um motivo específico. Status recebido: " + firstNonBlank(status, "desconhecido") + "."
            );
            throw new PagamentoException(
                    motivo.message(),
                    motivo.code(),
                    motivo.details(),
                    HttpStatus.PAYMENT_REQUIRED
            );
        }

        return new PagamentoIniciarResponse(subscriptionId, null, status, null, null);
    }

    // ──────────────────────────────────────────────────────────────
    // Polling de status de uma cobrança (chargeId)
    // ──────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    @Transactional
    public Map<String, Object> verificarStatusCobranca(String chargeId) {
        Map<String, Object> response = pagarmeClient()
                .get().uri("/charges/" + chargeId)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> res.bodyToMono(String.class)
                        .flatMap(b -> Mono.error(criarPagamentoException(
                                res.statusCode(),
                                b,
                                "Não foi possível verificar o pagamento. Tente novamente."
                        ))))
                .bodyToMono(Map.class).block();

        if (response == null) {
            throw erroPagamentoIndisponivel("Não foi possível verificar o pagamento. Tente novamente.");
        }

        String status = (String) response.get("status");
        Map<String, Object> result = new HashMap<>();
        result.put("status", status);

        if ("paid".equals(normalizarStatus(status))) {
            String doneKey = REDIS_PREFIX + chargeId + REDIS_DONE_SUFFIX;
            Boolean done = (Boolean) redisTemplate.opsForValue().get(doneKey);

            if (done == null) {
                // Descobre o orderId pelo chargeId
                String orderId = (String) redisTemplate.opsForValue().get("charge_order:" + chargeId);
                if (orderId != null) {
                    Object pendingData = redisTemplate.opsForValue().get(REDIS_PREFIX + orderId);
                    if (pendingData != null) {
                        PagamentoIniciarRequest req = objectMapper.convertValue(pendingData, PagamentoIniciarRequest.class);
                        criarContaCliente(req, orderId);
                        redisTemplate.opsForValue().set(doneKey, true, 10, TimeUnit.MINUTES);
                        redisTemplate.delete(REDIS_PREFIX + orderId);
                        redisTemplate.delete("charge_order:" + chargeId);
                    }
                }
            }
        } else if (isStatusFalha(status)) {
            MotivoPagamento motivo = extrairMotivoPagamento(
                    response,
                    "PIX não confirmado. Gere um novo código ou tente outra forma de pagamento."
            );
            result.put("message", motivo.message());
            result.put("error", motivo.message());
            result.put("code", motivo.code());
            if (motivo.details() != null && !motivo.details().isBlank()) {
                result.put("details", motivo.details());
            }
        }

        return result;
    }

    @SuppressWarnings("unchecked")
    @Transactional
    public Map<String, Object> verificarStatusAssinatura(String subscriptionId) {
        Map<String, Object> response = pagarmeClient()
                .get().uri("/subscriptions/" + subscriptionId)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> res.bodyToMono(String.class)
                        .flatMap(b -> Mono.error(criarPagamentoException(
                                res.statusCode(),
                                b,
                                "Não foi possível verificar a assinatura. Tente novamente."
                        ))))
                .bodyToMono(Map.class).block();

        if (response == null) {
            throw erroPagamentoIndisponivel("Não foi possível verificar a assinatura. Tente novamente.");
        }

        String status = asString(response.get("status"));
        Map<String, Object> result = new HashMap<>();
        result.put("status", status);
        result.put("subscriptionId", subscriptionId);

        if ("active".equals(normalizarStatus(status))) {
            Object pendingData = redisTemplate.opsForValue().get(REDIS_PREFIX + subscriptionId);
            if (pendingData != null) {
                PagamentoIniciarRequest req = objectMapper.convertValue(pendingData, PagamentoIniciarRequest.class);
                criarContaClientePendente(req, subscriptionId);
            }
            result.put("message", "Assinatura ativada.");
        } else if (isStatusFalha(status)) {
            MotivoPagamento motivo = extrairMotivoPagamento(
                    response,
                    "A Pagar.me não ativou a assinatura e não informou um motivo específico. Status recebido: " + firstNonBlank(status, "desconhecido") + "."
            );
            result.put("message", motivo.message());
            result.put("error", motivo.message());
            result.put("code", motivo.code());
            if (motivo.details() != null && !motivo.details().isBlank()) {
                result.put("details", motivo.details());
            }
        } else {
            result.put("message", "Cartão verificado pelo banco. Aguardando confirmação da primeira cobrança pela Pagar.me.");
            result.put("code", "payment_pending");
        }

        return result;
    }

    // ──────────────────────────────────────────────────────────────
    // Cancelamento de assinatura
    // ──────────────────────────────────────────────────────────────
    @Transactional
    public void cancelarAssinatura(String subscriptionId) {
        AssinaturaModel assinatura = assinaturaRepository.findByPagarmeSubscription(subscriptionId)
                .orElseThrow(() -> new PagamentoException(
                        "Assinatura não encontrada.",
                        "subscription_not_found",
                        null,
                        HttpStatus.NOT_FOUND
                ));

        if (assinatura.getStatus() == StatusAssinatura.CANCELED) {
            return;
        }

        LocalDate dataInicio = assinatura.getDataInicio();
        if (dataInicio == null || LocalDate.now().isAfter(dataInicio.plusDays(15))) {
            throw new PagamentoException(
                    "O cancelamento só é permitido nos primeiros 15 dias após a assinatura.",
                    "cancellation_period_expired",
                    null,
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        pagarmeClient()
                .delete().uri("/subscriptions/" + subscriptionId)
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> res.bodyToMono(String.class)
                        .flatMap(b -> Mono.error(criarPagamentoException(
                                res.statusCode(),
                                b,
                                "Não foi possível cancelar a assinatura. Tente novamente."
                        ))))
                .toBodilessEntity()
                .block();

        assinatura.setStatus(StatusAssinatura.CANCELED);
        assinaturaRepository.save(assinatura);
        log.info("Assinatura cancelada: {}", subscriptionId);
    }

    // ──────────────────────────────────────────────────────────────
    // Chamado pelo WebhookController
    // ──────────────────────────────────────────────────────────────
    @SuppressWarnings("unchecked")
    @Transactional
    public void processarWebhook(String eventType, Map<String, Object> data) {
        switch (eventType) {
            case "charge.paid" -> {
                Map<String, Object> subscription = (Map<String, Object>) data.get("subscription");
                if (subscription == null) break;
                String subscriptionId = (String) subscription.get("id");
                String chargeId = (String) data.get("id");

                // Ativa ou mantém ativa a assinatura
                assinaturaRepository.findByPagarmeSubscription(subscriptionId).ifPresent(a -> {
                    a.setStatus(StatusAssinatura.ACTIVE);
                    a.setProximoCobranca(LocalDate.now().plusMonths(1));
                    assinaturaRepository.save(a);
                });

                // Cartão pendente: a conta só é criada depois que a primeira cobrança confirma.
                String doneKey = REDIS_PREFIX + chargeId + REDIS_DONE_SUFFIX;
                Boolean done = (Boolean) redisTemplate.opsForValue().get(doneKey);
                if (done == null) {
                    Object pendingData = redisTemplate.opsForValue().get(REDIS_PREFIX + subscriptionId);
                    if (pendingData != null) {
                        PagamentoIniciarRequest req = objectMapper.convertValue(pendingData, PagamentoIniciarRequest.class);
                        criarContaClientePendente(req, subscriptionId);
                        redisTemplate.opsForValue().set(doneKey, true, 10, TimeUnit.MINUTES);
                    }
                }
            }
            case "charge.payment_failed" -> {
                Map<String, Object> subscription = (Map<String, Object>) data.get("subscription");
                if (subscription == null) break;
                String subscriptionId = (String) subscription.get("id");
                assinaturaRepository.findByPagarmeSubscription(subscriptionId).ifPresent(a -> {
                    a.setStatus(StatusAssinatura.PAST_DUE);
                    assinaturaRepository.save(a);
                    log.warn("Pagamento falhou para assinatura: {}", subscriptionId);
                });
            }
            case "subscription.canceled" -> {
                String subscriptionId = (String) data.get("id");
                assinaturaRepository.findByPagarmeSubscription(subscriptionId).ifPresent(a -> {
                    a.setStatus(StatusAssinatura.CANCELED);
                    assinaturaRepository.save(a);
                    log.info("Assinatura cancelada: {}", subscriptionId);
                });
            }
        }
    }

    // ──────────────────────────────────────────────────────────────
    // Cria conta do cliente e registra a assinatura no banco
    // ──────────────────────────────────────────────────────────────
    @Transactional
    protected void criarContaCliente(PagamentoIniciarRequest req, String subscriptionId) {
        ClienteDTO clienteDTO = new ClienteDTO();
        clienteDTO.setCpf(req.cpf());
        clienteDTO.setTelefone(req.telefone());
        if (req.escritorioId() != null) clienteDTO.setEscritorioId(req.escritorioId());

        UsuarioRequest usuarioRequest = UsuarioRequest.builder()
                .email(req.email()).nome(req.nome()).senhaHash(req.senha())
                .role(Role.CLIENTE).ativo(true).clienteDTO(clienteDTO)
                .build();

        usuarioService.registerUser(usuarioRequest);

        clienteRepository.findByUsuario_Email(req.email()).ifPresent(cliente -> {
            AssinaturaModel assinatura = new AssinaturaModel();
            assinatura.setCliente(cliente);
            assinatura.setPagarmeSubscription(subscriptionId);
            assinatura.setPlano(req.plano());
            assinatura.setCiclo(req.ciclo());
            assinatura.setStatus(StatusAssinatura.ACTIVE);
            assinatura.setDataInicio(LocalDate.now());
            assinatura.setProximoCobranca(LocalDate.now().plusMonths(1));
            assinaturaRepository.save(assinatura);
            log.info("Assinatura criada: {} {} - sub {}", req.plano(), req.ciclo(), subscriptionId);
        });
    }

    private void criarContaClientePendente(PagamentoIniciarRequest req, String subscriptionId) {
        String doneKey = REDIS_PREFIX + subscriptionId + REDIS_DONE_SUFFIX;
        Boolean done = (Boolean) redisTemplate.opsForValue().get(doneKey);
        if (Boolean.TRUE.equals(done)) {
            return;
        }

        criarContaCliente(req, subscriptionId);
        redisTemplate.opsForValue().set(doneKey, true, 10, TimeUnit.MINUTES);
        redisTemplate.delete(REDIS_PREFIX + subscriptionId);
    }

    // ──────────────────────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────────────────────
    private boolean isStatusPendente(String status) {
        String value = normalizarStatus(status);
        return value == null
                || "pending".equals(value)
                || "processing".equals(value)
                || "future".equals(value);
    }

    private boolean isStatusFalha(String status) {
        String value = normalizarStatus(status);
        return "failed".equals(value)
                || "canceled".equals(value)
                || "cancelled".equals(value)
                || "unpaid".equals(value)
                || "past_due".equals(value)
                || "chargedback".equals(value);
    }

    private String normalizarStatus(String status) {
        return status == null || status.isBlank() ? null : status.trim().toLowerCase();
    }

    private void validarUnicidade(PagamentoIniciarRequest req) {
        Map<String, String> erros = new java.util.LinkedHashMap<>();
        if (usuarioRepository.existsByEmail(req.email().trim().toLowerCase()))
            erros.put("email", "E-mail já cadastrado.");
        String cpfDigits = req.cpf().replaceAll("\\D", "");
        String cpfFormatado = cpfDigits.length() == 11
                ? cpfDigits.substring(0,3)+"."+cpfDigits.substring(3,6)+"."+cpfDigits.substring(6,9)+"-"+cpfDigits.substring(9)
                : req.cpf();
        if (clienteRepository.existsByCpf(cpfDigits) || clienteRepository.existsByCpf(cpfFormatado))
            erros.put("cpf", "CPF já cadastrado.");
        String telDigits = req.telefone().replaceAll("\\D", "");
        String telFormatado = telDigits.length() == 11
                ? "("+telDigits.substring(0,2)+") "+telDigits.substring(2,7)+"-"+telDigits.substring(7)
                : req.telefone();
        if (clienteRepository.existsByTelefone(telDigits) || clienteRepository.existsByTelefone(telFormatado))
            erros.put("telefone", "Telefone já cadastrado.");
        if (!erros.isEmpty())
            throw new com.advocacychat.backend.exceptions.UniqueFieldException(erros);
    }

    private void validarDadosBasicos(PagamentoIniciarRequest req) {
        if (req == null) {
            throw new PagamentoException(
                    "Dados de pagamento não enviados.",
                    "missing_payment_data",
                    null,
                    HttpStatus.BAD_REQUEST
            );
        }
        exigirCampo(req.nome(), "Nome obrigatório para iniciar o pagamento.", "missing_name");
        exigirCampo(req.email(), "E-mail obrigatório para iniciar o pagamento.", "missing_email");
        exigirCampo(req.telefone(), "Telefone obrigatório para iniciar o pagamento.", "missing_phone");
        exigirCampo(req.cpf(), "CPF obrigatório para iniciar o pagamento.", "missing_document");
        exigirCampo(req.plano(), "Plano obrigatório para iniciar o pagamento.", "missing_plan");
        exigirCampo(req.ciclo(), "Ciclo do plano obrigatório para iniciar o pagamento.", "missing_cycle");
    }

    private void validarDadosCartao(PagamentoIniciarRequest req) {
        if (!"credit_card".equals(req.metodo()) && !"debit_card".equals(req.metodo())) {
            throw new PagamentoException(
                    "Método de pagamento inválido para cartão.",
                    "invalid_payment_method",
                    null,
                    HttpStatus.BAD_REQUEST
            );
        }

        String numeroCartao = onlyDigits(req.cardNumber());
        if (numeroCartao.length() < 13 || numeroCartao.length() > 19) {
            throw new PagamentoException(
                    "Número do cartão inválido. Confira os dígitos informados.",
                    "invalid_card_number",
                    null,
                    HttpStatus.BAD_REQUEST
            );
        }

        exigirCampo(req.cardHolderName(), "Nome impresso no cartão é obrigatório.", "missing_card_holder_name");

        int expMonth = parseCardNumber(req.cardExpMonth(), "Mês de validade do cartão inválido.", "invalid_card_expiration");
        int expYear = parseCardNumber(req.cardExpYear(), "Ano de validade do cartão inválido.", "invalid_card_expiration");
        LocalDate hoje = LocalDate.now();
        if (expMonth < 1 || expMonth > 12
                || expYear < hoje.getYear()
                || (expYear == hoje.getYear() && expMonth < hoje.getMonthValue())) {
            throw new PagamentoException(
                    "Validade do cartão inválida ou expirada.",
                    "invalid_card_expiration",
                    null,
                    HttpStatus.BAD_REQUEST
            );
        }

        String cvv = onlyDigits(req.cardCvv());
        if (cvv.length() < 3 || cvv.length() > 4) {
            throw new PagamentoException(
                    "CVV inválido. Confira o código de segurança do cartão.",
                    "invalid_card_cvv",
                    null,
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private void exigirCampo(String value, String message, String code) {
        if (value == null || value.isBlank()) {
            throw new PagamentoException(message, code, null, HttpStatus.BAD_REQUEST);
        }
    }

    private int parseCardNumber(String value, String message, String code) {
        try {
            return Integer.parseInt(value);
        } catch (RuntimeException ex) {
            throw new PagamentoException(message, code, null, HttpStatus.BAD_REQUEST);
        }
    }

    private Map<String, Object> buildCustomer(PagamentoIniciarRequest req) {
        String phone = req.telefone().replaceAll("\\D", "");
        Map<String, Object> mobilePhone = new HashMap<>();
        mobilePhone.put("country_code", "55");
        mobilePhone.put("area_code", phone.length() >= 2 ? phone.substring(0, 2) : "11");
        mobilePhone.put("number", phone.length() > 2 ? phone.substring(2) : phone);

        Map<String, Object> customer = new HashMap<>();
        customer.put("name", req.nome());
        customer.put("email", req.email());
        customer.put("type", "individual");
        customer.put("document", req.cpf().replaceAll("\\D", ""));
        customer.put("document_type", "CPF");
        customer.put("phones", Map.of("mobile_phone", mobilePhone));
        return customer;
    }

    private Map<String, Object> buildCardData(PagamentoIniciarRequest req) {
        Map<String, Object> card = new HashMap<>();
        card.put("number", onlyDigits(req.cardNumber()));
        card.put("holder_name", req.cardHolderName());
        card.put("exp_month", Integer.parseInt(req.cardExpMonth()));
        card.put("exp_year", Integer.parseInt(req.cardExpYear()));
        card.put("cvv", onlyDigits(req.cardCvv()));
        card.put("billing_address", buildBillingAddress(req));
        return card;
    }

    private Map<String, Object> buildBillingAddress(PagamentoIniciarRequest req) {
        String line1 = req.billingLine1() != null && !req.billingLine1().isBlank()
                ? req.billingLine1() : "Rua Principal, 1";
        String zipCode = req.billingZipCode() != null && !req.billingZipCode().isBlank()
                ? req.billingZipCode().replaceAll("\\D", "") : "01310100";
        String city = req.billingCity() != null && !req.billingCity().isBlank()
                ? req.billingCity() : "Sao Paulo";
        String state = req.billingState() != null && !req.billingState().isBlank()
                ? req.billingState().toUpperCase() : "SP";

        Map<String, Object> billing = new HashMap<>();
        billing.put("line_1", line1);
        billing.put("zip_code", zipCode);
        billing.put("city", city);
        billing.put("state", state);
        billing.put("country", "BR");
        return billing;
    }

    private WebClient pagarmeClient() {
        String encoded = Base64.getEncoder().encodeToString((pagarmeApiKey + ":").getBytes(StandardCharsets.UTF_8));
        return webClientBuilder.baseUrl(PAGARME_BASE_URL)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + encoded)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    private void addIdempotencyHeader(HttpHeaders headers, String key) {
        String idempotencyKey = normalizarIdempotencyKey(key);
        if (idempotencyKey != null) {
            headers.set("Idempotency-Key", idempotencyKey);
        }
    }

    private String normalizarIdempotencyKey(String key) {
        if (key == null || key.isBlank()) return null;
        String normalized = key.trim().replaceAll("[^A-Za-z0-9._:-]", "-");
        return normalized.length() <= 120 ? normalized : normalized.substring(0, 120);
    }

    private PagamentoException erroPagamentoIndisponivel(String message) {
        return new PagamentoException(message, "payment_provider_unavailable", null, HttpStatus.BAD_GATEWAY);
    }

    @SuppressWarnings("unchecked")
    private PagamentoException criarPagamentoException(HttpStatusCode statusCode, String body, String fallbackMessage) {
        Map<String, Object> payload = null;
        if (body != null && !body.isBlank()) {
            try {
                payload = objectMapper.readValue(body, Map.class);
            } catch (Exception ignored) {
                payload = null;
            }
        }

        MotivoPagamento motivo = payload != null
                ? extrairMotivoPagamento(payload, fallbackMessage)
                : new MotivoPagamento(fallbackMessage, "payment_provider_error", resumirBody(body));

        return new PagamentoException(
                motivo.message(),
                motivo.code(),
                motivo.details(),
                resolverStatusPagamento(statusCode)
        );
    }

    private HttpStatus resolverStatusPagamento(HttpStatusCode statusCode) {
        if (statusCode == null) {
            return HttpStatus.BAD_GATEWAY;
        }

        HttpStatus resolved = HttpStatus.resolve(statusCode.value());
        if (resolved == HttpStatus.PAYMENT_REQUIRED) {
            return HttpStatus.PAYMENT_REQUIRED;
        }
        if (statusCode.is4xxClientError()) {
            return HttpStatus.BAD_REQUEST;
        }

        return resolved != null ? resolved : HttpStatus.BAD_GATEWAY;
    }

    private MotivoPagamento extrairMotivoPagamento(Map<String, Object> payload, String fallbackMessage) {
        String providerMessage = firstNonBlank(
                extrairErroLista(payload, "message"),
                findFirstString(payload, List.of(
                        "acquirer_message",
                        "acquirer_return_message",
                        "acquirer_response_message",
                        "gateway_message",
                        "gateway_response_message",
                        "processor_message",
                        "refusal_reason",
                        "refusal_message",
                        "refuse_reason",
                        "status_message",
                        "message",
                        "error",
                        "reason",
                        "status_reason"
                ))
        );

        String code = firstNonBlank(
                extrairErroLista(payload, "code"),
                findFirstString(payload, List.of(
                        "acquirer_return_code",
                        "acquirer_response_code",
                        "gateway_response_code",
                        "return_code",
                        "refusal_code",
                        "decline_code",
                        "status_reason",
                        "code",
                        "reason"
                )),
                "payment_refused"
        );

        if (containsAny(normalizar(providerMessage), "plan not found", "plano nao encontrado")) {
            code = "plan_not_found";
        }

        String userMessage = traduzirMensagemPagamento(providerMessage, code, fallbackMessage);
        String details = providerMessage != null && !normalizar(providerMessage).equals(normalizar(userMessage))
                ? providerMessage
                : null;

        return new MotivoPagamento(userMessage, code, details);
    }

    @SuppressWarnings("unchecked")
    private String extrairErroLista(Map<String, Object> payload, String key) {
        Object errors = payload.get("errors");
        if (errors instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    String value = asString(((Map<String, Object>) map).get(key));
                    if (value != null) return value;
                }
                String value = asString(item);
                if (value != null) return value;
            }
        }

        if (errors instanceof Map<?, ?> map) {
            Object direct = ((Map<String, Object>) map).get(key);
            String directValue = asString(direct);
            if (directValue != null) return directValue;

            for (Object value : map.values()) {
                String nestedValue = asString(value);
                if (nestedValue != null) return nestedValue;
                if (value instanceof List<?> nestedList && !nestedList.isEmpty()) {
                    String first = asString(nestedList.get(0));
                    if (first != null) return first;
                }
            }
        }

        return null;
    }

    private String findFirstString(Object source, List<String> keys) {
        if (source instanceof Map<?, ?> map) {
            for (String key : keys) {
                if (map.containsKey(key)) {
                    String value = asString(map.get(key));
                    if (value != null) return value;
                }
            }

            for (Object value : map.values()) {
                String found = findFirstString(value, keys);
                if (found != null) return found;
            }
        }

        if (source instanceof List<?> list) {
            for (Object item : list) {
                String found = findFirstString(item, keys);
                if (found != null) return found;
            }
        }

        return null;
    }

    private String traduzirMensagemPagamento(String providerMessage, String code, String fallbackMessage) {
        String normalized = normalizar((providerMessage == null ? "" : providerMessage) + " " + (code == null ? "" : code));

        if (containsAny(normalized, "plan not found", "plano nao encontrado", "plan_not_found")) {
            return "Plano de assinatura não encontrado na Pagar.me para a chave atual. O sistema vai recriar o plano de teste; atualize a página de pagamento e tente novamente.";
        }

        if (containsAny(normalized, "insufficient", "not sufficient", "saldo insuficiente", "funds", "limite insuficiente")
                || codeContains(code, "51", "116")) {
            return "Pagamento recusado por saldo ou limite insuficiente. Verifique o limite disponível ou use outro cartão.";
        }

        if (containsAny(normalized, "invalid card", "invalid account number", "numero do cartao", "card number", "check digit")
                || codeContains(code, "14", "131", "503")) {
            return "Número do cartão inválido. Confira os dados digitados ou use outro cartão.";
        }

        if (containsAny(normalized, "cvv", "cvc", "security code", "codigo de seguranca", "card code")
                || codeContains(code, "13", "82", "97", "517")) {
            return "CVV inválido. Confira o código de segurança do cartão.";
        }

        if (containsAny(normalized + " " + normalizar(fallbackMessage), "pix")
                && containsAny(normalized, "expired", "expirado", "canceled", "cancelado")) {
            return "PIX expirado ou cancelado. Gere um novo código para tentar novamente.";
        }

        if (containsAny(normalized, "document", "cpf", "email", "phone", "telefone", "customer", "invalid parameter", "required")) {
            return "Dados cadastrais inválidos. Confira nome, e-mail, telefone e CPF antes de tentar novamente.";
        }

        if (containsAny(normalized, "expired", "expirado", "validade", "expiration")
                || codeContains(code, "54")) {
            return "Cartão expirado ou validade inválida. Confira a validade ou use outro cartão.";
        }

        if (containsAny(normalized, "fraud", "antifraud", "suspected", "suspeita", "security")) {
            return "Pagamento recusado por validação de segurança. Entre em contato com o banco ou use outro cartão.";
        }

        if (containsAny(normalized, "nao autorizado", "não autorizado", "not authorized", "authorization failed", "transacao nao autorizada", "transação não autorizada")) {
            return "Pagamento não autorizado pelo banco ou pela adquirente. Autorize a compra no app do banco ou use outro cartão.";
        }

        if (containsAny(normalized, "do not honor", "issuer", "emissor", "declined", "refused", "denied", "unauthorized", "not permitted")
                || codeContains(code, "05", "57", "58", "59", "62", "63")) {
            return "Pagamento recusado pelo banco emissor. Autorize a compra com o banco ou use outro cartão.";
        }

        return firstNonBlank(providerMessage, fallbackMessage, "Pagamento não aprovado. Tente novamente ou use outra forma de pagamento.");
    }

    private boolean containsAny(String value, String... terms) {
        if (value == null) return false;
        for (String term : terms) {
            if (value.contains(normalizar(term))) {
                return true;
            }
        }
        return false;
    }

    private boolean codeContains(String code, String... candidates) {
        if (code == null || code.isBlank()) return false;
        String normalizedCode = normalizar(code).replaceAll("[^a-z0-9]", "");
        for (String candidate : candidates) {
            String normalizedCandidate = normalizar(candidate).replaceAll("[^a-z0-9]", "");
            if (normalizedCode.equals(normalizedCandidate) || normalizedCode.endsWith(normalizedCandidate)) {
                return true;
            }
        }
        return false;
    }

    private String normalizar(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase();
        return normalized.replaceAll("\\s+", " ").trim();
    }

    private String onlyDigits(String value) {
        return value == null ? "" : value.replaceAll("\\D", "");
    }

    private String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String asString(Object value) {
        if (value == null) return null;
        if (value instanceof String str) {
            return str.isBlank() ? null : str;
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        return null;
    }

    private String resumirBody(String body) {
        if (body == null || body.isBlank()) return null;
        String normalized = body.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 350 ? normalized : normalized.substring(0, 350);
    }

    private record MotivoPagamento(String message, String code, String details) {}
}
