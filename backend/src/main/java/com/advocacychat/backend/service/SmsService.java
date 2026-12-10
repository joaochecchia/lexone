package com.advocacychat.backend.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Service
public class SmsService {

    @Value("${twilio.account.sid:}")
    private String accountSid;

    @Value("${twilio.auth.token:}")
    private String authToken;

    @Value("${twilio.phone.number:}")
    private String fromNumber;

    public boolean isConfigured() {
        return !accountSid.isBlank() && !authToken.isBlank() && !fromNumber.isBlank();
    }

    public void enviarCodigoVerificacao(String telefone, String codigo, String proposito) {
        String mensagem = switch (proposito) {
            case "cadastro"      -> "Lexone: seu código de verificação é " + codigo + ". Expira em 5 minutos.";
            case "alterar_dados" -> "Lexone: código para alteração de dados: " + codigo + ". Expira em 5 minutos.";
            default              -> "Lexone: código de verificação: " + codigo + ". Expira em 5 minutos.";
        };

        String url = "https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setBasicAuth(accountSid, authToken);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("From", fromNumber);
        body.add("To", formatarParaE164(telefone));
        body.add("Body", mensagem);

        new RestTemplate().postForEntity(url, new HttpEntity<>(body, headers), String.class);
    }

    private String formatarParaE164(String telefone) {
        String digits = telefone.replaceAll("\\D", "");
        if (!digits.startsWith("55")) {
            digits = "55" + digits;
        }
        return "+" + digits;
    }
}
