package com.advocacychat.backend.controlller;

import com.advocacychat.backend.service.PagamentoService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/pagamento")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.payment.enabled", havingValue = "true")
public class WebhookController {

    @Value("${pagarme.webhook.secret:}")
    private String webhookSecret;

    private final PagamentoService pagamentoService;
    private final ObjectMapper objectMapper;

    @SuppressWarnings("unchecked")
    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(
            @RequestHeader(value = "x-hub-signature", required = false) String signature,
            @RequestBody String rawBody
    ) {
        if (!webhookSecret.isBlank() && !verificarAssinatura(rawBody, signature)) {
            log.warn("Webhook com assinatura inválida");
            return ResponseEntity.status(401).build();
        }

        try {
            Map<String, Object> event = objectMapper.readValue(rawBody, Map.class);
            String type = (String) event.get("type");
            Map<String, Object> data = (Map<String, Object>) event.get("data");

            if (type != null && data != null) {
                log.info("Webhook pagar.me: {}", type);
                pagamentoService.processarWebhook(type, data);
            }
        } catch (Exception e) {
            log.error("Erro ao processar webhook: {}", e.getMessage());
        }

        return ResponseEntity.ok().build();
    }

    private boolean verificarAssinatura(String body, String signature) {
        if (signature == null || signature.isBlank()) return false;
        try {
            String algo = signature.startsWith("sha256=") ? "HmacSHA256" : "HmacSHA1";
            String hash = signature.contains("=") ? signature.split("=", 2)[1] : signature;
            Mac mac = Mac.getInstance(algo);
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), algo));
            String computed = HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
            return computed.equalsIgnoreCase(hash);
        } catch (Exception e) {
            log.error("Erro ao verificar assinatura webhook: {}", e.getMessage());
            return false;
        }
    }
}
