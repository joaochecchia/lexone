package com.advocacychat.backend.controlller;

import com.advocacychat.backend.request.PagamentoIniciarRequest;
import com.advocacychat.backend.response.PagamentoIniciarResponse;
import com.advocacychat.backend.service.PagamentoService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/pagamento")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.payment.enabled", havingValue = "true")
public class PagamentoController {

    private final PagamentoService pagamentoService;

    @PostMapping("/pix")
    public ResponseEntity<PagamentoIniciarResponse> criarPix(@RequestBody PagamentoIniciarRequest request) {
        return ResponseEntity.ok(pagamentoService.criarPix(request));
    }

    @PostMapping("/cartao")
    public ResponseEntity<PagamentoIniciarResponse> criarCartao(@RequestBody PagamentoIniciarRequest request) {
        return ResponseEntity.ok(pagamentoService.criarCartao(request));
    }

    @PostMapping("/debito")
    public ResponseEntity<PagamentoIniciarResponse> criarDebito(@RequestBody PagamentoIniciarRequest request) {
        return ResponseEntity.ok(pagamentoService.criarDebito(request));
    }

    @GetMapping("/status/cobranca/{chargeId}")
    public ResponseEntity<Map<String, Object>> verificarStatus(@PathVariable String chargeId) {
        return ResponseEntity.ok(pagamentoService.verificarStatusCobranca(chargeId));
    }

    @GetMapping("/status/assinatura/{subscriptionId}")
    public ResponseEntity<Map<String, Object>> verificarStatusAssinatura(@PathVariable String subscriptionId) {
        return ResponseEntity.ok(pagamentoService.verificarStatusAssinatura(subscriptionId));
    }

    @DeleteMapping("/assinatura/{subscriptionId}")
    public ResponseEntity<Void> cancelarAssinatura(@PathVariable String subscriptionId) {
        pagamentoService.cancelarAssinatura(subscriptionId);
        return ResponseEntity.noContent().build();
    }
}
