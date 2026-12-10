package com.advocacychat.backend.service;

import com.advocacychat.backend.config.StorageProperties;
import com.advocacychat.backend.dto.MensagemAnexoDTO;
import com.advocacychat.backend.exceptions.BusinessRuleException;
import com.advocacychat.backend.exceptions.NotFindObjectByIdentifierException;
import com.advocacychat.backend.model.MensagemAnexoModel;
import com.advocacychat.backend.model.MensagemModel;
import com.advocacychat.backend.repository.MensagemAnexoRepository;
import com.advocacychat.backend.repository.MensagensRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MensagemAnexoService {

    private final ObjectStorageService objectStorageService;
    private final MensagemAnexoRepository mensagemAnexoRepository;
    private final MensagensRepository mensagensRepository;
    private final StorageProperties storageProperties;
    private final DocumentoExtracaoService documentoExtracaoService;

    public List<AnexoProcessado> processarEArmazenar(Long chatId, List<MultipartFile> arquivos) {
        List<MultipartFile> normalizados = normalizarArquivos(arquivos);
        if (normalizados.isEmpty()) {
            return List.of();
        }

        if (normalizados.size() > storageProperties.getMaxFiles()) {
            throw new BusinessRuleException(
                    "Envie no máximo " + storageProperties.getMaxFiles() + " anexos por mensagem.",
                    HttpStatus.BAD_REQUEST
            );
        }

        List<AnexoProcessado> processados = new ArrayList<>();
        for (MultipartFile arquivo : normalizados) {
            processados.add(processarArquivo(chatId, arquivo));
        }

        return processados;
    }

    @Transactional
    public List<MensagemAnexoDTO> salvarMetadados(Long mensagemId, List<AnexoProcessado> anexos) {
        if (anexos == null || anexos.isEmpty()) {
            return List.of();
        }

        MensagemModel mensagem = mensagensRepository.findById(mensagemId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException("Mensagem não encontrada: " + mensagemId));

        List<MensagemAnexoModel> modelos = anexos.stream()
                .map(anexo -> {
                    MensagemAnexoModel model = new MensagemAnexoModel();
                    model.setMensagem(mensagem);
                    model.setNomeOriginal(anexo.nomeOriginal());
                    model.setObjectKey(anexo.objectKey());
                    model.setMimeType(anexo.mimeType());
                    model.setTamanho(anexo.tamanho());
                    return model;
                })
                .toList();

        return mensagemAnexoRepository.saveAll(modelos)
                .stream()
                .map(this::toDto)
                .toList();
    }

    public String montarAnalise(List<AnexoProcessado> anexos) {
        if (anexos == null || anexos.isEmpty()) {
            return null;
        }

        List<String> partes = anexos.stream()
                .map(AnexoProcessado::analise)
                .filter(analise -> analise != null && !analise.isBlank())
                .toList();

        return partes.isEmpty() ? null : String.join("\n\n", partes);
    }

    public MensagemAnexoModel buscarPorId(Long anexoId) {
        return mensagemAnexoRepository.findById(anexoId)
                .orElseThrow(() -> new NotFindObjectByIdentifierException("Anexo não encontrado: " + anexoId));
    }

    public MensagemAnexoDTO toDto(MensagemAnexoModel model) {
        MensagemAnexoDTO dto = new MensagemAnexoDTO();
        dto.setId(model.getId());
        dto.setNomeOriginal(model.getNomeOriginal());
        dto.setMimeType(model.getMimeType());
        dto.setTamanho(model.getTamanho());
        dto.setDataEnvio(model.getDataEnvio());
        return dto;
    }

    private AnexoProcessado processarArquivo(Long chatId, MultipartFile arquivo) {
        String nomeOriginal = limparNomeArquivo(arquivo.getOriginalFilename());
        byte[] bytes = lerBytes(arquivo, nomeOriginal);

        validarTamanho(bytes.length, nomeOriginal);

        String extensao = extrairExtensao(nomeOriginal);
        String mimeType = detectarMimeType(bytes, extensao, nomeOriginal);
        String objectKey = gerarObjectKey(chatId, extensao);
        String analise = analisarConteudo(nomeOriginal, mimeType, bytes);

        objectStorageService.upload(objectKey, bytes, mimeType);

        return new AnexoProcessado(nomeOriginal, objectKey, mimeType, (long) bytes.length, analise);
    }

    private List<MultipartFile> normalizarArquivos(List<MultipartFile> arquivos) {
        if (arquivos == null) {
            return List.of();
        }

        return arquivos.stream()
                .filter(arquivo -> arquivo != null)
                .toList();
    }

    private byte[] lerBytes(MultipartFile arquivo, String nomeOriginal) {
        try {
            return arquivo.getBytes();
        } catch (IOException ex) {
            throw new BusinessRuleException("Não foi possível ler o anexo " + nomeOriginal + ".", HttpStatus.BAD_REQUEST);
        }
    }

    private void validarTamanho(long tamanho, String nomeOriginal) {
        if (tamanho <= 0) {
            throw new BusinessRuleException("O anexo " + nomeOriginal + " está vazio.", HttpStatus.BAD_REQUEST);
        }

        if (tamanho > storageProperties.getMaxFileSizeBytes()) {
            throw new BusinessRuleException(
                    "O anexo " + nomeOriginal + " excede o tamanho máximo permitido.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private String detectarMimeType(byte[] bytes, String extensao, String nomeOriginal) {
        if ("pdf".equals(extensao) && temPrefixoAscii(bytes, "%PDF")) {
            return DocumentoExtracaoService.PDF;
        }

        if ("png".equals(extensao) && bytes.length >= 8
                && HexFormat.of().formatHex(bytes, 0, 8).equalsIgnoreCase("89504e470d0a1a0a")) {
            return DocumentoExtracaoService.PNG;
        }

        if (("jpg".equals(extensao) || "jpeg".equals(extensao))
                && bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            return DocumentoExtracaoService.JPEG;
        }

        if ("docx".equals(extensao) && bytes.length >= 4
                && bytes[0] == 'P'
                && bytes[1] == 'K') {
            return DocumentoExtracaoService.DOCX;
        }

        throw new BusinessRuleException(
                "Tipo de arquivo não permitido para " + nomeOriginal + ". Use PDF, DOCX, PNG, JPG ou JPEG.",
                HttpStatus.BAD_REQUEST
        );
    }

    private boolean temPrefixoAscii(byte[] bytes, String prefixo) {
        if (bytes.length < prefixo.length()) {
            return false;
        }

        for (int i = 0; i < prefixo.length(); i++) {
            if ((char) bytes[i] != prefixo.charAt(i)) {
                return false;
            }
        }

        return true;
    }

    private String analisarConteudo(String nomeOriginal, String mimeType, byte[] bytes) {
        DocumentoExtracaoService.DocumentoExtraido documento =
                documentoExtracaoService.extrair(nomeOriginal, mimeType, bytes);
        return documento.analise();
    }

    private String gerarObjectKey(Long chatId, String extensao) {
        return "chats/" + chatId + "/" + UUID.randomUUID() + "." + extensao;
    }

    private String limparNomeArquivo(String nomeOriginal) {
        String nome = nomeOriginal == null || nomeOriginal.isBlank() ? "arquivo" : nomeOriginal;
        nome = Paths.get(nome).getFileName().toString();
        nome = StringUtils.cleanPath(nome);
        return nome.isBlank() ? "arquivo" : nome;
    }

    private String extrairExtensao(String nomeOriginal) {
        int indice = nomeOriginal.lastIndexOf('.');
        if (indice < 0 || indice == nomeOriginal.length() - 1) {
            throw new BusinessRuleException(
                    "O anexo " + nomeOriginal + " precisa ter extensão PDF, DOCX, PNG, JPG ou JPEG.",
                    HttpStatus.BAD_REQUEST
            );
        }

        return nomeOriginal.substring(indice + 1).toLowerCase(Locale.ROOT);
    }

    public record AnexoProcessado(
            String nomeOriginal,
            String objectKey,
            String mimeType,
            Long tamanho,
            String analise
    ) {}
}
