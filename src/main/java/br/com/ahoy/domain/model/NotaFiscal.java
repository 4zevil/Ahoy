package br.com.ahoy.domain.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

@Entity
@Table(name = "notas_fiscais")
public class NotaFiscal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String numero;

    @Column(name = "data_emissao", nullable = false)
    private LocalDateTime dataEmissao;

    @Column(name = "valor_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorTotal;

    @Column(name = "dados_comprador", nullable = false, length = 300)
    private String dadosComprador;

    @Column(name = "dados_vendedores", nullable = false, length = 500)
    private String dadosVendedores;

    @Column(name = "forma_pagamento", nullable = false, length = 200)
    private String formaPagamento;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false, unique = true)
    private Pedido pedido;

    protected NotaFiscal() {
    }

    NotaFiscal(Pedido pedido) {
        this.pedido = pedido;
        this.dataEmissao = LocalDateTime.now();
        this.numero = "NF-AHOY-" + this.dataEmissao.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + String.format("%04d", pedido.getId() == null ? 0 : pedido.getId() % 10000);
        this.valorTotal = pedido.getValorTotal();
        this.dadosComprador = pedido.getCliente().getNome() + " (CPF: " + mascararCpf(pedido.getCliente().getCpf()) + ")";
        this.dadosVendedores = pedido.getItens().stream()
                .map(i -> i.getProduto().getVendedor().getNomeLoja())
                .distinct()
                .collect(Collectors.joining(", "));
        this.formaPagamento = pedido.getPagamento().getDetalhesResumo();
    }

    private static String mascararCpf(String cpf) {
        if (cpf == null || cpf.length() != 11) return "***.***.***-**";
        return "***." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-**";
    }

    public String exibir() {
        StringBuilder sb = new StringBuilder();
        sb.append("NOTA FISCAL SIMULADA (SEM VALIDADE FISCAL) - ").append(numero).append("\n");
        sb.append("Emissão: ").append(dataEmissao).append("\n");
        sb.append("Comprador: ").append(dadosComprador).append("\n");
        sb.append("Entrega: ").append(pedido.getEnderecoEntrega().formatar()).append("\n");
        sb.append("Vendedor(es): ").append(dadosVendedores).append("\n");
        sb.append("Pagamento: ").append(formaPagamento).append("\n");
        sb.append("Itens:\n");
        for (ItemPedido item : pedido.getItens()) {
            sb.append(" - ").append(item.getNomeProduto())
                    .append(" x").append(item.getQuantidade())
                    .append(" @ R$ ").append(item.getPrecoUnitario())
                    .append(" = R$ ").append(item.calcularSubtotal()).append("\n");
        }
        sb.append("TOTAL: R$ ").append(valorTotal);
        return sb.toString();
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDateTime getDataEmissao() { return dataEmissao; }
    public BigDecimal getValorTotal() { return valorTotal; }
    public String getDadosComprador() { return dadosComprador; }
    public String getDadosVendedores() { return dadosVendedores; }
    public String getFormaPagamento() { return formaPagamento; }
}
