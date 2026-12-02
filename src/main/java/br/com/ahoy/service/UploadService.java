package br.com.ahoy.service;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Serviço de armazenamento local de imagens de produtos (UC007).
 */
@Service
public class UploadService {

    private static final long TAMANHO_MAXIMO_BYTES = 5L * 1024 * 1024;
    private static final Set<String> EXTENSOES_PERMITIDAS = Set.of("png", "jpg", "jpeg", "webp");
    private static final Map<String, Set<String>> CONTENT_TYPES_PERMITIDOS = Map.of(
            "image/png", Set.of("png"),
            "image/jpeg", Set.of("jpg", "jpeg"),
            "image/jpg", Set.of("jpg", "jpeg"),
            "image/webp", Set.of("webp")
    );

    private final Path diretorioUpload;

    public UploadService(@Value("${ahoy.upload.dir:./uploads}") String uploadDir) {
        this.diretorioUpload = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    public String salvarImagem(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Selecione uma imagem para envio.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO_BYTES) {
            throw new RegraDeNegocioException(
                    "A imagem enviada excede o tamanho máximo permitido (5 MB).",
                    HttpStatus.PAYLOAD_TOO_LARGE
            );
        }

        String contentType = arquivo.getContentType() == null
                ? ""
                : arquivo.getContentType().trim().toLowerCase(Locale.ROOT);
        Set<String> extensoesDoTipo = CONTENT_TYPES_PERMITIDOS.get(contentType);
        if (extensoesDoTipo == null) {
            throw new RegraDeNegocioException("Formato de imagem inválido. Envie PNG, JPG, JPEG ou WEBP.");
        }

        String extensao = extrairExtensao(arquivo.getOriginalFilename());
        if (!EXTENSOES_PERMITIDAS.contains(extensao) || !extensoesDoTipo.contains(extensao)) {
            throw new RegraDeNegocioException("Extensão de arquivo não permitida. Utilize png, jpg, jpeg ou webp.");
        }

        String nomeSeguro = UUID.randomUUID() + "." + extensao;
        try {
            Files.createDirectories(diretorioUpload);
            Path destino = diretorioUpload.resolve(nomeSeguro).normalize();
            if (!destino.startsWith(diretorioUpload)) {
                throw new RegraDeNegocioException("Nome de arquivo inválido.");
            }
            try (InputStream entrada = arquivo.getInputStream()) {
                Files.copy(entrada, destino, StandardCopyOption.REPLACE_EXISTING);
            }
            return "/uploads/" + nomeSeguro;
        } catch (IOException ex) {
            throw new RegraDeNegocioException(
                    "Não foi possível armazenar a imagem enviada.",
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
        }
    }

    private String extrairExtensao(String nomeOriginal) {
        if (Validacao.vazio(nomeOriginal)) {
            return "";
        }
        String apenasNome = Paths.get(nomeOriginal.trim()).getFileName().toString();
        int idx = apenasNome.lastIndexOf('.');
        if (idx < 0 || idx == apenasNome.length() - 1) {
            return "";
        }
        return apenasNome.substring(idx + 1).toLowerCase(Locale.ROOT);
    }
}
