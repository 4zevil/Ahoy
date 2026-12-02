package br.com.ahoy.dto;

import br.com.ahoy.domain.enums.StatusPagamento;
import br.com.ahoy.domain.enums.StatusPedido;
import br.com.ahoy.domain.enums.TipoPagamento;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class PedidoDtos {
    private PedidoDtos() {}

    public record ItemCarrinhoRequest(
            @NotNull Long produtoId,
            @Min(1) int quantidade
    ) {}

    public record AtualizarQuantidadeRequest(@Min(0) int quantidade) {}

    public record ItemCarrinhoResponse(
            Long produtoId,
            String nomeProduto,
            String fotoUrl,
            BigDecimal precoUnitario,
            int quantidade,
            int estoqueDisponivel,
            BigDecimal subtotal,
            boolean disponivel,
            String motivoIndisponibilidade
    ) {}

    public record CarrinhoResponse(
            Long id,
            List<ItemCarrinhoResponse> itens,
            BigDecimal valorTotal,
            boolean possuiIndisponiveis,
            BigDecimal saldoDisponivel,
            boolean saldoSuficiente
    ) {}

    public record DadosCartaoRequest(
            String numero,
            String titular,
            String validade,
            String cvv
    ) {}

    public record FinalizarCompraRequest(
            @NotNull Long enderecoId,
            @NotNull TipoPagamento tipoPagamento,
            DadosCartaoRequest cartao,
            @NotBlank String senhaConfirmacao
    ) {}

    public record ItemPedidoResponse(
            Long produtoId,
            String nomeProduto,
            int quantidade,
            BigDecimal precoUnitario,
            BigDecimal subtotal,
            Long vendedorId,
            String nomeLoja
    ) {}

    public record NotaFiscalResponse(
            String numero,
            LocalDateTime dataEmissao,
            BigDecimal valorTotal,
            String dadosComprador,
            String dadosVendedores,
            String formaPagamento,
            String textoFormatado
    ) {}

    public record PedidoResponse(
            Long id,
            LocalDateTime dataHora,
            StatusPedido status,
            String enderecoEntregaFormatado,
            BigDecimal valorTotal,
            TipoPagamento tipoPagamento,
            StatusPagamento statusPagamento,
            String detalhesPagamento,
            List<ItemPedidoResponse> itens,
            NotaFiscalResponse notaFiscal
    ) {}
}
