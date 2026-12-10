package com.advocacychat.backend.service;

import com.advocacychat.backend.config.StorageProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentoExtracaoService {

    public static final String PDF = "application/pdf";
    public static final String DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    public static final String PNG = "image/png";
    public static final String JPEG = "image/jpeg";

    private static final int LIMITE_TEXTO = 12000;
    private static final int MAX_ANALISES_VISUAIS_POR_DOCUMENTO = 3;
    private static final int MIN_CARACTERES_TEXTO_POR_PAGINA = 80;
    private static final int PDF_RENDER_DPI = 120;

    private final ChatGPTService chatGPTService;
    private final StorageProperties storageProperties;

    public DocumentoExtraido extrair(String nomeOriginal, String mimeType, byte[] bytes) {
        return switch (mimeType) {
            case PDF -> extrairPdf(nomeOriginal, bytes);
            case DOCX -> extrairDocx(nomeOriginal, bytes);
            case PNG, JPEG -> new DocumentoExtraido(analisarImagem(nomeOriginal, mimeType, bytes), 1, 1);
            default -> new DocumentoExtraido(null, 0, 0);
        };
    }

    private DocumentoExtraido extrairPdf(String nomeOriginal, byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFRenderer renderer = new PDFRenderer(document);
            PDFTextStripper stripper = new PDFTextStripper();
            List<String> textosPorPagina = new ArrayList<>();
            List<String> analisesVisuais = new ArrayList<>();
            int paginasComVisualDetectado = 0;

            for (int pagina = 1; pagina <= document.getNumberOfPages(); pagina++) {
                stripper.setStartPage(pagina);
                stripper.setEndPage(pagina);

                String textoPagina = normalizarTexto(stripper.getText(document));
                if (!textoPagina.isBlank()) {
                    textosPorPagina.add("Pagina " + pagina + ": " + textoPagina);
                }

                PDPage pdPage = document.getPage(pagina - 1);
                boolean contemImagem = contemImagem(pdPage.getResources());
                boolean pareceEscaneada = textoPagina.length() < MIN_CARACTERES_TEXTO_POR_PAGINA;

                if (contemImagem || pareceEscaneada) {
                    paginasComVisualDetectado++;
                    if (analisesVisuais.size() < MAX_ANALISES_VISUAIS_POR_DOCUMENTO) {
                        analisesVisuais.add(analisarPaginaPdf(nomeOriginal, pagina, renderer));
                    }
                }
            }

            String textoExtraido = limitarTexto(String.join("\n", textosPorPagina));
            return montarResultadoArquivo(nomeOriginal, textoExtraido, analisesVisuais, paginasComVisualDetectado);
        } catch (IOException ex) {
            log.warn("Erro ao extrair conteúdo do PDF {}", nomeOriginal, ex);
            return new DocumentoExtraido("Arquivo " + nomeOriginal + ": não foi possível extrair texto do PDF.", 0, 0);
        }
    }

    private DocumentoExtraido extrairDocx(String nomeOriginal, byte[] bytes) {
        try (
                XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes));
                XWPFWordExtractor extractor = new XWPFWordExtractor(document)
        ) {
            String textoExtraido = limitarTexto(normalizarTexto(extractor.getText()));
            List<String> analisesVisuais = analisarImagensDocx(nomeOriginal, document.getAllPictures());
            int imagensDetectadas = document.getAllPictures().size();
            return montarResultadoArquivo(nomeOriginal, textoExtraido, analisesVisuais, imagensDetectadas);
        } catch (IOException ex) {
            log.warn("Erro ao extrair conteúdo do DOCX {}", nomeOriginal, ex);
            return new DocumentoExtraido("Arquivo " + nomeOriginal + ": não foi possível extrair texto do DOCX.", 0, 0);
        }
    }

    private DocumentoExtraido montarResultadoArquivo(
            String nomeOriginal,
            String textoExtraido,
            List<String> analisesVisuais,
            int itensVisuaisDetectados
    ) {
        List<String> secoes = new ArrayList<>();

        if (textoExtraido == null || textoExtraido.isBlank()) {
            secoes.add("Texto extraído localmente: nenhum texto encontrado.");
        } else {
            secoes.add("Texto extraído localmente:\n" + textoExtraido.trim());
        }

        if (analisesVisuais != null && !analisesVisuais.isEmpty()) {
            secoes.add("Conteúdo visual analisado:\n" + String.join("\n\n", analisesVisuais));
        }

        int analisados = analisesVisuais == null ? 0 : analisesVisuais.size();
        if (itensVisuaisDetectados > analisados) {
            secoes.add("Observação: foram detectados " + itensVisuaisDetectados
                    + " itens visuais/páginas com imagem; " + analisados
                    + " foram analisados automaticamente para controlar custo.");
        }

        return new DocumentoExtraido(
                "Arquivo " + nomeOriginal + ":\n" + String.join("\n\n", secoes),
                analisados,
                itensVisuaisDetectados
        );
    }

    private List<String> analisarImagensDocx(String nomeOriginal, List<XWPFPictureData> imagens) {
        if (imagens == null || imagens.isEmpty()) {
            return List.of();
        }

        List<String> analises = new ArrayList<>();
        int indice = 1;
        for (XWPFPictureData imagem : imagens) {
            if (analises.size() >= MAX_ANALISES_VISUAIS_POR_DOCUMENTO) {
                break;
            }

            byte[] dados = imagem.getData();
            String mimeType = detectarMimeImagemDocx(imagem);
            if (!PNG.equals(mimeType) && !JPEG.equals(mimeType)) {
                indice++;
                continue;
            }

            String nomeImagem = nomeOriginal + " - imagem " + indice;
            analises.add(analisarImagem(nomeImagem, mimeType, dados));
            indice++;
        }

        return analises;
    }

    private String analisarPaginaPdf(String nomeOriginal, int pagina, PDFRenderer renderer) {
        try {
            BufferedImage image = renderer.renderImageWithDPI(pagina - 1, PDF_RENDER_DPI);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            return analisarImagem(nomeOriginal + " - pagina " + pagina, PNG, output.toByteArray());
        } catch (IOException ex) {
            log.warn("Erro ao renderizar página {} do PDF {}", pagina, nomeOriginal, ex);
            return "Página " + pagina + ": não foi possível analisar visualmente.";
        }
    }

    private String analisarImagem(String nomeImagem, String mimeType, byte[] bytes) {
        try {
            String analise = chatGPTService.analisarImagem(nomeImagem, mimeType, bytes)
                    .block(Duration.ofSeconds(storageProperties.getImageAnalysisTimeoutSeconds()));

            if (analise == null || analise.isBlank()) {
                return "Imagem " + nomeImagem + ": análise não retornou conteúdo.";
            }

            return "Imagem " + nomeImagem + ":\n" + analise.trim();
        } catch (Exception ex) {
            log.warn("Erro ao analisar imagem {}", nomeImagem, ex);
            return "Imagem " + nomeImagem + ": não foi possível analisar automaticamente.";
        }
    }

    private boolean contemImagem(PDResources resources) throws IOException {
        if (resources == null) {
            return false;
        }

        for (COSName nome : resources.getXObjectNames()) {
            PDXObject xObject = resources.getXObject(nome);
            if (xObject instanceof PDImageXObject) {
                return true;
            }

            if (xObject instanceof PDFormXObject form && contemImagem(form.getResources())) {
                return true;
            }
        }

        return false;
    }

    private String detectarMimeImagemDocx(XWPFPictureData imagem) {
        try {
            String contentType = imagem.getPackagePart().getContentType();
            if (contentType != null && !contentType.isBlank()) {
                return contentType;
            }
        } catch (Exception ignored) {
            // fallback por extensão abaixo
        }

        String extensao = imagem.suggestFileExtension();
        if (extensao == null) {
            return "";
        }

        return switch (extensao.toLowerCase(Locale.ROOT)) {
            case "png" -> PNG;
            case "jpg", "jpeg" -> JPEG;
            default -> "";
        };
    }

    private String limitarTexto(String texto) {
        if (texto == null) {
            return "";
        }

        return texto.length() <= LIMITE_TEXTO ? texto : texto.substring(0, LIMITE_TEXTO);
    }

    private String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }

        return texto.replaceAll("\\s+", " ").trim();
    }

    public record DocumentoExtraido(
            String analise,
            int itensVisuaisAnalisados,
            int itensVisuaisDetectados
    ) {}
}
