package br.com.ahoy.domain.model;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "carrinhos")
public class Carrinho {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false, unique = true)
    private Cliente cliente;

    @OneToMany(mappedBy = "carrinho", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemCarrinho> itens = new ArrayList<>();

    protected Carrinho() {
    }

    public Carrinho(Cliente cliente) {
        if (cliente == null) {
            throw new RegraDeNegocioException("Cliente é obrigatório para criar carrinho.");
        }
        this.cliente = cliente;
    }

    public void adicionarItem(Produto produto, int quantidade) {
        if (produto == null || !produto.estaDisponivelParaCompra()) {
            throw new RegraDeNegocioException("Produto indisponível no momento (RN12 / UC004).");
        }
        if (quantidade <= 0) {
            throw new RegraDeNegocioException("Quantidade deve ser maior que zero.");
        }
        Optional<ItemCarrinho> existente = buscarItemPorProduto(produto.getId());
        int novaQuantidade = existente.map(i -> i.getQuantidade() + quantidade).orElse(quantidade);
        if (!produto.temEstoque(novaQuantidade)) {
            throw new RegraDeNegocioException("Quantidade solicitada superior ao estoque disponível (RN03).");
        }
        if (existente.isPresent()) {
            existente.get().alterarQuantidade(novaQuantidade);
        } else {
            this.itens.add(new ItemCarrinho(this, produto, novaQuantidade));
        }
    }

    public void alterarQuantidade(Long produtoId, int quantidade) {
        ItemCarrinho item = buscarItemPorProduto(produtoId)
                .orElseThrow(() -> new RegraDeNegocioException("Item não encontrado no carrinho."));
        if (quantidade <= 0) {
            this.itens.remove(item);
            return;
        }
        Produto produto = item.getProduto();
        if (!produto.estaDisponivelParaCompra()) {
            throw new RegraDeNegocioException("Produto indisponível no momento (RN12).");
        }
        if (!produto.temEstoque(quantidade)) {
            throw new RegraDeNegocioException("Quantidade solicitada superior ao estoque disponível (RN03).");
        }
        item.alterarQuantidade(quantidade);
    }

    public void removerItem(Long produtoId) {
        this.itens.removeIf(item -> item.getProduto().getId().equals(produtoId));
    }

    public BigDecimal calcularTotal() {
        return itens.stream()
                .map(ItemCarrinho::calcularSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public boolean estaVazio() {
        return itens.isEmpty();
    }

    public void limpar() {
        this.itens.clear();
    }

    private Optional<ItemCarrinho> buscarItemPorProduto(Long produtoId) {
        return itens.stream()
                .filter(item -> item.getProduto().getId().equals(produtoId))
                .findFirst();
    }

    public Long getId() { return id; }
    public Cliente getCliente() { return cliente; }

    /** Seção 5.2: devolve cópia somente leitura dos itens. */
    public List<ItemCarrinho> getItens() {
        return Collections.unmodifiableList(itens);
    }
}
