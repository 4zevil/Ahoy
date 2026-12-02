package br.com.ahoy.dto;

import br.com.ahoy.domain.enums.StatusDenuncia;
import br.com.ahoy.domain.enums.TipoAlvoDenuncia;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public final class DenunciaDtos {
    private DenunciaDtos() {}

    public record CriarDenunciaRequest(
            @NotNull TipoAlvoDenuncia tipoAlvo,
            @NotNull Long alvoId,
            @NotBlank String motivo,
            @NotBlank String descricao
    ) {}

    public record AtualizarStatusDenunciaRequest(@NotNull StatusDenuncia status) {}

    public record SuspensaoRequest(@NotBlank String motivo) {}

    public record DenunciaResponse(
            Long id,
            String protocolo,
            String motivo,
            String descricao,
            LocalDateTime dataHora,
            StatusDenuncia status,
            TipoAlvoDenuncia tipoAlvo,
            Long alvoId,
            String alvoNome,
            Long denuncianteId,
            String denuncianteNome,
            boolean jaExistiaEmAberto,
            boolean lida,
            boolean alvoSuspenso
    ) {}
}
