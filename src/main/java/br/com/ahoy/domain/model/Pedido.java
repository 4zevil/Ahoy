package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.StatusPagamento;
import br.com.ahoy.domain.enums.StatusPedido;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "pedidos")
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusPedido status = StatusPedido.PENDENTE;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Embedded
    private EnderecoEntrega enderecoEntrega;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemPedido> itens = new ArrayList<>();

    @Column(name = "valor_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorTotal;

    @OneToOne(optional = false, cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "pagamento_id", nullable = false)
    private Pagamento pagamento;

    @OneToOne(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private NotaFiscal notaFiscal;

    protected Pedido() {
    }

    public Pedido(Cliente cliente, EnderecoEntrega enderecoEntrega, List<ItemCarrinho> itensCarrinho, Pagamento pagamento) {
        if (cliente == null) {
            throw new RegraDeNegocioException("Todo pedido deve estar associado a um usuário (RN07).");
        }
        if (enderecoEntrega == null) {
            throw new RegraDeNegocioException("Endereço de entrega é obrigatório (RF17).");
        }
        if (itensCarrinho == null || itensCarrinho.isEmpty()) {
            throw new RegraDeNegocioException("Não é possível finalizar um pedido vazio (RN04).");
        }
        if (pagamento == null) {
            throw new RegraDeNegocioException("Pagamento é obrigatório.");
        }
        this.cliente = cliente;
        this.enderecoEntrega = enderecoEntrega;
        this.pagamento = pagamento;
        this.dataHora = LocalDateTime.now();
        this.status = StatusPedido.PENDENTE;

        for (ItemCarrinho ic : itensCarrinho) {
            this.itens.add(new ItemPedido(this, ic.getProduto(), ic.getQuantidade()));
        }
        this.valorTotal = calcularTotal();
    }

    public BigDecimal calcularTotal() {
        return itens.stream()
                .map(ItemPedido::calcularSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void confirmar() {
        if (this.pagamento.getStatus() != StatusPagamento.APROVADO) {
            throw new RegraDeNegocioException("O pedido só pode ser confirmado após aprovação do pagamento.");
        }
        this.status = StatusPedido.APROVADO;
    }

    public void avancarStatus() {
        switch (this.status) {
            case PENDENTE -> this.status = StatusPedido.APROVADO;
            case APROVADO -> this.status = StatusPedido.ENVIADO;
            case ENVIADO -> this.status = StatusPedido.ENTREGUE;
            case ENTREGUE -> throw new RegraDeNegocioException("O pedido já foi entregue.");
            case CANCELADO -> throw new RegraDeNegocioException("Pedido cancelado não pode avançar de status.");
        }
    }

    public void cancelar() {
        if (this.status == StatusPedido.CANCELADO) {
            throw new RegraDeNegocioException("O pedido já está cancelado.");
        }
        if (this.status == StatusPedido.ENVIADO || this.status == StatusPedido.ENTREGUE) {
            throw new RegraDeNegocioException("Pedidos já enviados ou entregues não podem ser cancelados (RF14).");
        }
        boolean pagamentoAprovado = this.pagamento.getStatus() == StatusPagamento.APROVADO;
        for (ItemPedido item : this.itens) {
            item.getProduto().reporEstoque(item.getQuantidade());
            if (pagamentoAprovado) {
                item.getProduto().getVendedor().estornarSaldo(item.calcularSubtotal());
            }
        }
        if (pagamentoAprovado) {
            this.cliente.creditarSaldo(this.valorTotal);
            this.pagamento.estornar();
        }
        this.status = StatusPedido.CANCELADO;
    }

    public NotaFiscal gerarNotaFiscal() {
        if (this.status == StatusPedido.CANCELADO) {
            throw new RegraDeNegocioException("Não há nota fiscal para pedido cancelado (UC018).");
        }
        if (this.pagamento.getStatus() != StatusPagamento.APROVADO) {
            throw new RegraDeNegocioException("A nota fiscal ainda não está disponível pois o pagamento não foi aprovado (UC018).");
        }
        if (this.notaFiscal == null) {
            this.notaFiscal = new NotaFiscal(this);
        }
        return this.notaFiscal;
    }

    public Long getId() { return id; }
    public LocalDateTime getDataHora() { return dataHora; }
    public StatusPedido getStatus() { return status; }
    public Cliente getCliente() { return cliente; }
    public EnderecoEntrega getEnderecoEntrega() { return enderecoEntrega; }
    public List<ItemPedido> getItens() { return Collections.unmodifiableList(itens); }
    public BigDecimal getValorTotal() { return valorTotal; }
    public Pagamento getPagamento() { return pagamento; }
    public NotaFiscal getNotaFiscal() { return notaFiscal; }
}
