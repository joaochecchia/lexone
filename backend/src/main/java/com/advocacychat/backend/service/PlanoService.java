package com.advocacychat.backend.service;

import com.advocacychat.backend.model.PlanoModel;
import com.advocacychat.backend.repository.PlanoRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlanoService {

    @Value("${pagarme.api.key}")
    private String pagarmeApiKey;

    @Value("${app.payment.enabled:false}")
    private boolean paymentEnabled;

    @Value("${pagarme.plano.basico.mensal:100}")
    private int basicoMensal;

    @Value("${pagarme.plano.basico.anual:100}")
    private int basicoAnual;

    @Value("${pagarme.plano.premium.mensal:100}")
    private int premiumMensal;

    @Value("${pagarme.plano.premium.anual:100}")
    private int premiumAnual;

    @Value("${pagarme.plano.empresarial.mensal:100}")
    private int empresarialMensal;

    @Value("${pagarme.plano.empresarial.anual:100}")
    private int empresarialAnual;

    private final PlanoRepository planoRepository;
    private final WebClient.Builder webClientBuilder;

    private static final String PAGARME_BASE_URL = "https://api.pagar.me/core/v5";

    private record PlanoDefinicao(String nome, String ciclo, int preco, Integer cycles) {}

    @PostConstruct
    public void inicializarPlanos() {
        if (!paymentEnabled) {
            log.info("Pagamentos desativados; sincronizacao de planos pagar.me ignorada.");
            return;
        }

        List<PlanoDefinicao> definicoes = List.of(
            new PlanoDefinicao("Básico",       "mensal", basicoMensal,       null),
            new PlanoDefinicao("Básico",       "anual",  basicoAnual,        12),
            new PlanoDefinicao("Premium",      "mensal", premiumMensal,      null),
            new PlanoDefinicao("Premium",      "anual",  premiumAnual,       12),
            new PlanoDefinicao("Empresarial",  "mensal", empresarialMensal,  null),
            new PlanoDefinicao("Empresarial",  "anual",  empresarialAnual,   12)
        );

        for (PlanoDefinicao def : definicoes) {
            try {
                var planoExistente = planoRepository.findByNomeAndCiclo(def.nome(), def.ciclo());
                if (planoExistente.isEmpty()) {
                    criarPlanoNoPagarme(def);
                } else if (planoExistente.get().getValorCentavos() != def.preco()) {
                    sincronizarPrecoPlano(planoExistente.get(), def);
                }
            } catch (Exception e) {
                log.error("Erro ao sincronizar plano {}/{} no pagar.me: {}", def.nome(), def.ciclo(), e.getMessage());
            }
        }
        log.info("Planos pagar.me sincronizados.");
    }

    public String getPlanId(String nome, String ciclo) {
        exigirPagamentoAtivo();

        PlanoDefinicao def = resolverDefinicao(nome, ciclo);
        PlanoModel plano = planoRepository.findByNomeAndCiclo(def.nome(), def.ciclo())
                .orElseGet(() -> criarPlanoNoPagarme(def));

        if (plano.getValorCentavos() == null || plano.getValorCentavos() != def.preco()) {
            sincronizarPrecoPlano(plano, def);
        } else if (!planoExisteNoPagarme(plano.getPagarmePlanId())) {
            log.warn("Plano {} {} ({}) não existe na conta pagar.me atual. Criando substituto de R$ {}.",
                    def.nome(), def.ciclo(), plano.getPagarmePlanId(), def.preco() / 100.0);
            criarPlanoSubstitutoNoPagarme(plano, def);
        }

        return plano.getPagarmePlanId();
    }

    private void exigirPagamentoAtivo() {
        if (!paymentEnabled) {
            throw new IllegalStateException("Fluxo de pagamento desativado.");
        }
    }

    public int getValor(String nome, String ciclo) {
        return planoRepository.findByNomeAndCiclo(nome, ciclo)
                .map(PlanoModel::getValorCentavos)
                .orElseThrow(() -> new RuntimeException("Plano não encontrado: " + nome + "/" + ciclo));
    }

    private void sincronizarPrecoPlano(PlanoModel plano, PlanoDefinicao def) {
        log.info("Preço do plano {} {} mudou de R$ {} para R$ {}. Criando novo plano no pagar.me e atualizando o ID local.",
                def.nome(), def.ciclo(), plano.getValorCentavos() / 100.0, def.preco() / 100.0);
        criarPlanoSubstitutoNoPagarme(plano, def);
    }

    private PlanoModel criarPlanoNoPagarme(PlanoDefinicao def) {
        Map<String, Object> response = criarPlanoPagarme(def);
        if (response == null) throw new RuntimeException("Resposta vazia ao criar plano");

        PlanoModel plano = new PlanoModel();
        plano.setNome(def.nome());
        plano.setCiclo(def.ciclo());
        plano.setPagarmePlanId((String) response.get("id"));
        plano.setValorCentavos(def.preco());
        planoRepository.save(plano);

        log.info("Plano criado no pagar.me: {} {} -> {}", def.nome(), def.ciclo(), response.get("id"));
        return plano;
    }

    private PlanoModel criarPlanoSubstitutoNoPagarme(PlanoModel plano, PlanoDefinicao def) {
        Map<String, Object> response = criarPlanoPagarme(def);
        if (response == null) throw new RuntimeException("Resposta vazia ao criar plano substituto");

        plano.setPagarmePlanId((String) response.get("id"));
        plano.setValorCentavos(def.preco());
        planoRepository.save(plano);

        log.info("Plano substituto criado no pagar.me: {} {} -> {}", def.nome(), def.ciclo(), response.get("id"));
        return plano;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> criarPlanoPagarme(PlanoDefinicao def) {
        return pagarmeClient()
                .post()
                .uri("/plans")
                .bodyValue(buildPlanoBody(def))
                .retrieve()
                .onStatus(HttpStatusCode::isError, res -> res.bodyToMono(String.class)
                        .flatMap(b -> Mono.error(new RuntimeException("Erro pagar.me: " + b))))
                .bodyToMono(Map.class)
                .block();
    }

    private Map<String, Object> buildPlanoBody(PlanoDefinicao def) {
        Map<String, Object> pricingScheme = new HashMap<>();
        pricingScheme.put("scheme_type", "unit");
        pricingScheme.put("price", def.preco());

        Map<String, Object> item = new HashMap<>();
        item.put("name", "Advocacia Chat - " + def.nome());
        item.put("quantity", 1);
        item.put("pricing_scheme", pricingScheme);

        Map<String, Object> body = new HashMap<>();
        body.put("name", def.nome() + " " + (def.ciclo().equals("anual") ? "Anual" : "Mensal"));
        body.put("items", List.of(item));
        body.put("interval", "month");
        body.put("interval_count", 1);
        body.put("billing_type", "prepaid");
        body.put("payment_methods", List.of("credit_card", "boleto"));
        if (def.cycles() != null) {
            body.put("cycles", def.cycles());
        }
        return body;
    }

    private boolean planoExisteNoPagarme(String planId) {
        if (planId == null || planId.isBlank()) {
            return false;
        }

        Boolean exists = pagarmeClient()
                .get()
                .uri("/plans/" + planId)
                .exchangeToMono(response -> {
                    if (response.statusCode().is2xxSuccessful()) {
                        return Mono.just(true);
                    }

                    return response.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .flatMap(body -> {
                                String normalizedBody = normalizarChave(body);
                                if (response.statusCode().value() == 404 || normalizedBody.contains("plan not found")) {
                                    return Mono.just(false);
                                }
                                return Mono.error(new RuntimeException("Erro pagar.me ao consultar plano: " + body));
                            });
                })
                .block();

        return Boolean.TRUE.equals(exists);
    }

    private PlanoDefinicao resolverDefinicao(String nome, String ciclo) {
        String plano = normalizarChave(nome);
        String periodicidade = normalizarChave(ciclo);

        return switch (plano + ":" + periodicidade) {
            case "basico:mensal" -> new PlanoDefinicao("Básico", "mensal", basicoMensal, null);
            case "basico:anual" -> new PlanoDefinicao("Básico", "anual", basicoAnual, 12);
            case "premium:mensal" -> new PlanoDefinicao("Premium", "mensal", premiumMensal, null);
            case "premium:anual" -> new PlanoDefinicao("Premium", "anual", premiumAnual, 12);
            case "empresarial:mensal" -> new PlanoDefinicao("Empresarial", "mensal", empresarialMensal, null);
            case "empresarial:anual" -> new PlanoDefinicao("Empresarial", "anual", empresarialAnual, 12);
            default -> throw new RuntimeException("Plano não encontrado: " + nome + "/" + ciclo);
        };
    }

    private String normalizarChave(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase();
    }

    private WebClient pagarmeClient() {
        String encoded = Base64.getEncoder().encodeToString((pagarmeApiKey + ":").getBytes(StandardCharsets.UTF_8));
        return webClientBuilder.baseUrl(PAGARME_BASE_URL)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + encoded)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
