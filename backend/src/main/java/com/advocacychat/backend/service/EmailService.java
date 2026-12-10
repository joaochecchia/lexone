package com.advocacychat.backend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String remetente;

    public void enviarCodigoVerificacao(String destinatario, String codigo, String proposito) {
        String assunto = "Código de verificação - Lexone";
        String texto = switch (proposito) {
            case "cadastro" -> """
                    Bem-vindo à Lexone!

                    Para confirmar seu e-mail e ativar sua conta, use o código abaixo:

                    %s

                    O código expira em 5 minutos.
                    Se você não criou uma conta, ignore este e-mail.
                    """.formatted(codigo);
            case "alterar_dados" -> """
                    Solicitação de alteração de dados - Lexone

                    Foi solicitada uma alteração nos seus dados cadastrais.
                    Para confirmar, use o código abaixo:

                    %s

                    O código expira em 5 minutos.
                    Se você não fez esta solicitação, ignore este e-mail e seus dados permanecem inalterados.
                    """.formatted(codigo);
            default -> "Seu código de verificação Lexone: %s\n\nExpira em 5 minutos.".formatted(codigo);
        };

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(remetente);
        message.setTo(destinatario);
        message.setSubject(assunto);
        message.setText(texto);
        mailSender.send(message);
    }
}
