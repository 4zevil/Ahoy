package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.StatusPedido;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * RF25 / Objetivo específico 4: Avaliação de produto permitida somente após entrega do pedido.
 */
@Entity
@Table(name = "avaliacoes",
        uniqueConstraints = @UniqueConstraint(columnNames = {"cliente_id", "produto_id", "pedido_id"}))
public class Avaliacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int nota;

    @Column(length = 800)
    private String comentario;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", nullable = false)
    private Pedido pedido;

    protected Avaliacao() {
    }

    public Avaliacao(Cliente cliente, Produto produto, Pedido pedido, int nota, String comentario) {
        if (cliente == null || produto == null || pedido == null) {
            throw new RegraDeNegocioException("Cliente, produto e pedido são obrigatórios para avaliar.");
        }
        if (!pedido.getCliente().getId().equals(cliente.getId())) {
            throw new RegraDeNegocioException("Você só pode avaliar produtos de seus próprios pedidos.");
        }
        if (pedido.getStatus() != StatusPedido.ENTREGUE) {
            throw new RegraDeNegocioException("A avaliação só é permitida após a entrega do pedido (RF25).");
        }
        boolean contemProduto = pedido.getItens().stream()
                .anyMatch(item -> item.getProduto().getId().equals(produto.getId()));
        if (!contemProduto) {
            throw new RegraDeNegocioException("Este produto não faz parte do pedido informado.");
        }
        if (nota < 1 || nota > 5) {
            throw new RegraDeNegocioException("A nota deve estar entre 1 e 5.");
        }
        this.cliente = cliente;
        this.produto = produto;
        this.pedido = pedido;
        this.nota = nota;
        this.comentario = comentario == null ? "" : comentario.trim();
        this.dataHora = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public int getNota() { return nota; }
    public String getComentario() { return comentario; }
    public LocalDateTime getDataHora() { return dataHora; }
    public Cliente getCliente() { return cliente; }
    public Produto getProduto() { return produto; }
    public Pedido getPedido() { return pedido; }
}
