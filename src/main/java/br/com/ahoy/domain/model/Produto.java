package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.StatusProduto;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Produto anunciado por um Vendedor (UML Figura 2 / RN09, RN10, RN12).
 */
@Entity
@Table(name = "produtos")
public class Produto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Long versao;

    @Column(nullable = false, length = 150)
    private String nome;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal preco;

    @Column(nullable = false)
    private int estoque;

    @Column(name = "foto_url", nullable = false, length = 500)
    private String fotoUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusProduto status = StatusProduto.ATIVO;

    @Column(name = "motivo_suspensao", length = 500)
    private String motivoSuspensao;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "vendedor_id", nullable = false)
    private Vendedor vendedor;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    protected Produto() {
    }

    public Produto(String nome, String descricao, BigDecimal preco, int estoque,
                   String fotoUrl, Vendedor vendedor, Categoria categoria) {
        if (vendedor == null) {
            throw new RegraDeNegocioException("Vendedor é obrigatório.");
        }
        vendedor.exigirDadosBancariosValidados();
        if (categoria == null || !categoria.isAtiva()) {
            throw new RegraDeNegocioException("Selecione uma categoria ativa.");
        }
        this.vendedor = vendedor;
        this.categoria = categoria;
        atualizarInformacoes(nome, descricao, preco, estoque, fotoUrl, categoria);
        this.status = StatusProduto.ATIVO;
    }

    public void atualizarInformacoes(String nome, String descricao, BigDecimal preco,
                                       int estoque, String fotoUrl, Categoria categoria) {
        if (this.status == StatusProduto.SUSPENSO) {
            throw new RegraDeNegocioException("Produto suspenso por um administrador não pode ser editado (UC008).");
        }
        if (Validacao.vazio(nome) || nome.trim().length() < 2) {
            throw new RegraDeNegocioException("Nome do produto é obrigatório.");
        }
        if (Validacao.vazio(descricao) || descricao.trim().length() < 5) {
            throw new RegraDeNegocioException("Descrição do produto é obrigatória (mínimo 5 caracteres).");
        }
        if (Validacao.vazio(fotoUrl)) {
            throw new RegraDeNegocioException("A foto do produto é obrigatória (UC007).");
        }
        if (categoria == null || !categoria.isAtiva()) {
            throw new RegraDeNegocioException("Selecione uma categoria ativa.");
        }
        alterarPreco(preco);
        if (estoque < 0) {
            throw new RegraDeNegocioException("O estoque não pode ser negativo (RN09).");
        }
        this.nome = nome.trim();
        this.descricao = descricao.trim();
        this.estoque = estoque;
        this.fotoUrl = fotoUrl.trim();
        this.categoria = categoria;
    }

    public boolean temEstoque(int quantidade) {
        return quantidade > 0 && this.estoque >= quantidade;
    }

    public boolean estaDisponivelParaCompra() {
        return this.status == StatusProduto.ATIVO
                && this.vendedor != null
                && this.vendedor.estaAtivo()
                && this.categoria != null
                && this.categoria.isAtiva();
    }

    /** Protege invariante de estoque (Seção 5.2 / RN03, RN06, RN12). */
    public void baixarEstoque(int quantidade) {
        if (!estaDisponivelParaCompra()) {
            throw new RegraDeNegocioException("Produto '" + this.nome + "' está indisponível para compra (RN12).");
        }
        if (quantidade <= 0) {
            throw new RegraDeNegocioException("Quantidade para baixa deve ser maior que zero.");
        }
        if (quantidade > this.estoque) {
            throw new RegraDeNegocioException("Item '" + this.nome + "' fora de estoque ou quantidade insuficiente.");
        }
        this.estoque -= quantidade;
    }

    public void reporEstoque(int quantidade) {
        if (quantidade <= 0) {
            throw new RegraDeNegocioException("Quantidade para reposição deve ser positiva.");
        }
        this.estoque += quantidade;
    }

    public void alterarPreco(BigDecimal novoPreco) {
        if (novoPreco == null || novoPreco.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException("O preço do produto deve ser maior que zero (RN09).");
        }
        this.preco = novoPreco.setScale(2, RoundingMode.HALF_UP);
    }

    public void desativar() {
        if (this.status == StatusProduto.SUSPENSO) {
            throw new RegraDeNegocioException("Produto já está suspenso por um administrador.");
        }
        this.status = StatusProduto.INATIVO;
    }

    /** UC008 fluxo 3a: vendedor não pode reativar produto SUSPENSO por administrador. */
    public void reativarPeloVendedor() {
        if (this.status == StatusProduto.SUSPENSO) {
            throw new RegraDeNegocioException("Produto suspenso por um administrador não pode ser reativado pelo vendedor (UC008).");
        }
        this.status = StatusProduto.ATIVO;
    }

    /** RN15: Toda suspensão exige um motivo. */
    public void suspender(String motivo) {
        if (this.status == StatusProduto.SUSPENSO) {
            throw new RegraDeNegocioException("O anúncio já está suspenso.");
        }
        if (Validacao.vazio(motivo)) {
            throw new RegraDeNegocioException("O motivo da suspensão é obrigatório (RN15).");
        }
        this.status = StatusProduto.SUSPENSO;
        this.motivoSuspensao = motivo.trim();
    }

    public void reativarPeloAdmin() {
        if (this.status != StatusProduto.SUSPENSO) {
            throw new RegraDeNegocioException("Apenas anúncios suspensos podem ser reativados pelo administrador.");
        }
        this.status = StatusProduto.ATIVO;
        this.motivoSuspensao = null;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getDescricao() { return descricao; }
    public BigDecimal getPreco() { return preco; }
    public int getEstoque() { return estoque; }
    public String getFotoUrl() { return fotoUrl; }
    public StatusProduto getStatus() { return status; }
    public String getMotivoSuspensao() { return motivoSuspensao; }
    public Vendedor getVendedor() { return vendedor; }
    public Categoria getCategoria() { return categoria; }
}
