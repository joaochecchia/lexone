package com.advocacychat.backend.service;

import com.advocacychat.backend.config.StorageProperties;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.Document;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentoExtracaoServiceTest {

    private FakeChatGPTService chatGPTService;
    private DocumentoExtracaoService service;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties();
        properties.setImageAnalysisTimeoutSeconds(2);
        chatGPTService = new FakeChatGPTService();
        service = new DocumentoExtracaoService(chatGPTService, properties);
    }

    @Test
    void deveExtrairTextoDeDocxSemChamarAnaliseVisual() throws Exception {
        byte[] docx = criarDocx("Marcador LEITURA_OK_2026 dentro do arquivo.");

        DocumentoExtracaoService.DocumentoExtraido resultado =
                service.extrair("teste.docx", DocumentoExtracaoService.DOCX, docx);

        assertThat(resultado.analise()).contains("LEITURA_OK_2026");
        assertThat(resultado.itensVisuaisDetectados()).isZero();
        assertThat(resultado.itensVisuaisAnalisados()).isZero();
        assertThat(chatGPTService.chamadas).isZero();
    }

    @Test
    void deveAnalisarImagemEmbutidaNoDocx() throws Exception {
        byte[] imagem = criarPng();
        byte[] docx = criarDocxComImagem("Texto principal do documento.", imagem);

        chatGPTService.resposta = "Comprovante visual com valor de R$ 100,00.";

        DocumentoExtracaoService.DocumentoExtraido resultado =
                service.extrair("comprovante.docx", DocumentoExtracaoService.DOCX, docx);

        assertThat(resultado.analise()).contains("Texto principal do documento.");
        assertThat(resultado.analise()).contains("Comprovante visual com valor de R$ 100,00.");
        assertThat(chatGPTService.ultimoNomeArquivo).contains("imagem 1");
        assertThat(chatGPTService.ultimoMimeType).isEqualTo(DocumentoExtracaoService.PNG);
        assertThat(resultado.itensVisuaisDetectados()).isEqualTo(1);
        assertThat(resultado.itensVisuaisAnalisados()).isEqualTo(1);
    }

    @Test
    void deveAnalisarImagemDireta() throws Exception {
        byte[] imagem = criarPng();

        chatGPTService.resposta = "Imagem com recibo legível.";

        DocumentoExtracaoService.DocumentoExtraido resultado =
                service.extrair("foto.png", DocumentoExtracaoService.PNG, imagem);

        assertThat(resultado.analise()).contains("Imagem com recibo legível.");
        assertThat(chatGPTService.ultimoNomeArquivo).isEqualTo("foto.png");
        assertThat(chatGPTService.ultimoMimeType).isEqualTo(DocumentoExtracaoService.PNG);
        assertThat(resultado.itensVisuaisDetectados()).isEqualTo(1);
        assertThat(resultado.itensVisuaisAnalisados()).isEqualTo(1);
    }

    private byte[] criarDocx(String texto) throws IOException {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.createRun().setText(texto);
            document.write(output);
            return output.toByteArray();
        }
    }

    private byte[] criarDocxComImagem(String texto, byte[] imagem) throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.createRun().setText(texto);

            XWPFRun imageRun = document.createParagraph().createRun();
            imageRun.addPicture(
                    new ByteArrayInputStream(imagem),
                    Document.PICTURE_TYPE_PNG,
                    "comprovante.png",
                    Units.toEMU(160),
                    Units.toEMU(80)
            );

            document.write(output);
            return output.toByteArray();
        }
    }

    private byte[] criarPng() throws IOException {
        BufferedImage image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                image.setRGB(x, y, x % 2 == 0 ? Color.WHITE.getRGB() : Color.LIGHT_GRAY.getRGB());
            }
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private static class FakeChatGPTService extends ChatGPTService {
        private int chamadas;
        private String resposta = "Análise visual padrão.";
        private String ultimoNomeArquivo;
        private String ultimoMimeType;

        private FakeChatGPTService() {
            super(WebClient.builder());
        }

        @Override
        public Mono<String> analisarImagem(String nomeArquivo, String mimeType, byte[] bytes) {
            chamadas++;
            ultimoNomeArquivo = nomeArquivo;
            ultimoMimeType = mimeType;
            return Mono.just(resposta);
        }
    }
}
