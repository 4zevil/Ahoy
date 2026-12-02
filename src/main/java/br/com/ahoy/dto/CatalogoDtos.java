package br.com.ahoy.dto;

import br.com.ahoy.domain.enums.StatusPedido;
import br.com.ahoy.domain.enums.StatusProduto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CatalogoDtos {
    private CatalogoDtos() {}

    public record CategoriaRequest(@NotBlank String nome, String descricao) {}

    public record CategoriaResponse(Long id, String nome, String descricao, boolean ativa) {}

    public record DadosBancariosRequest(
            @NotBlank String banco,
            @NotBlank String agencia,
            @NotBlank String conta,
            @NotBlank String documentoTitular
    ) {}

    public record DadosBancariosResponse(
            boolean validado,
            String banco,
            String agencia,
            String contaMascarada,
            BigDecimal saldoRecebido
    ) {}

    public record ProdutoRequest(
            @NotBlank String nome,
            @NotBlank String descricao,
            @NotNull @DecimalMin("0.01") BigDecimal preco,
            @Min(0) int estoque,
            @NotBlank String fotoUrl,
            @NotNull Long categoriaId
    ) {}

    public record ProdutoResumoResponse(
            Long id,
            String nome,
            String descricao,
            BigDecimal preco,
            int estoque,
            String fotoUrl,
            StatusProduto status,
            String motivoSuspensao,
            Long categoriaId,
            String categoriaNome,
            Long vendedorId,
            String nomeLoja,
            double mediaAvaliacoes,
            long totalAvaliacoes
    ) {}

    public record AvaliacaoRequest(
            @NotNull Long pedidoId,
            @NotNull Long produtoId,
            @Min(1) @Max(5) int nota,
            String comentario
    ) {}

    public record AvaliacaoResponse(
            Long id,
            int nota,
            String comentario,
            LocalDateTime dataHora,
            String autorNome,
            Long produtoId
    ) {}

    public record ProdutoDetalheResponse(
            ProdutoResumoResponse produto,
            List<AvaliacaoResponse> avaliacoes,
            List<ProdutoResumoResponse> relacionados
    ) {}

    public record VendaItemResponse(
            Long pedidoId,
            LocalDateTime dataHora,
            StatusPedido statusPedido,
            Long produtoId,
            String nomeProduto,
            int quantidade,
            BigDecimal precoUnitario,
            BigDecimal subtotal,
            String compradorNome
    ) {}

    public record VendasResumoResponse(
            boolean dadosBancariosValidados,
            String alertaDadosBancarios,
            BigDecimal saldoRecebido,
            BigDecimal totalPeriodo,
            List<VendaItemResponse> vendas
    ) {}
}
