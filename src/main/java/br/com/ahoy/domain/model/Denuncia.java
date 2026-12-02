package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.StatusDenuncia;
import br.com.ahoy.domain.enums.TipoAlvoDenuncia;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * UC005 / UC013 / RN11: Denúncia nasce obrigatoriamente com status EM_ANALISE.
 */
@Entity
@Table(name = "denuncias")
public class Denuncia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String protocolo;

    @Column(nullable = false, length = 120)
    private String motivo;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusDenuncia status = StatusDenuncia.EM_ANALISE;

    @Column(name = "lida", nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean lida = false;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "denunciante_id", nullable = false)
    private Cliente denunciante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "produto_denunciado_id")
    private Produto produtoDenunciado;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendedor_denunciado_id")
    private Vendedor vendedorDenunciado;

    protected Denuncia() {
    }

    public Denuncia(Cliente denunciante, String motivo, String descricao,
                    Produto produtoDenunciado, Vendedor vendedorDenunciado) {
        if (denunciante == null) {
            throw new RegraDeNegocioException("Denunciante é obrigatório.");
        }
        if (Validacao.vazio(motivo)) {
            throw new RegraDeNegocioException("O motivo da denúncia é obrigatório (UC005).");
        }
        if (Validacao.vazio(descricao) || descricao.trim().length() < 5) {
            throw new RegraDeNegocioException("Descreva o problema com pelo menos 5 caracteres (UC005).");
        }
        boolean temProduto = produtoDenunciado != null;
        boolean temVendedor = vendedorDenunciado != null;
        if (temProduto == temVendedor) {
            throw new RegraDeNegocioException("Informe exatamente um alvo: produto ou vendedor.");
        }
        this.denunciante = denunciante;
        this.motivo = motivo.trim();
        this.descricao = descricao.trim();
        this.produtoDenunciado = produtoDenunciado;
        this.vendedorDenunciado = vendedorDenunciado;
        this.dataHora = LocalDateTime.now();
        this.status = StatusDenuncia.EM_ANALISE;
        this.protocolo = "DEN-" + this.dataHora.getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    public void alterarStatus(StatusDenuncia novoStatus) {
        if (novoStatus == null) {
            throw new RegraDeNegocioException("Novo status da denúncia é obrigatório.");
        }
        this.status = novoStatus;
    }

    public void marcarComoLida() {
        this.lida = true;
    }

    public void exigirLidaParaDecisao() {
        if (!this.lida) {
            throw new RegraDeNegocioException("É necessário ler a denúncia antes de deixar passar ou suspender.");
        }
    }

    public TipoAlvoDenuncia getTipoAlvo() {
        return produtoDenunciado != null ? TipoAlvoDenuncia.PRODUTO : TipoAlvoDenuncia.VENDEDOR;
    }

    public Long getId() { return id; }
    public String getProtocolo() { return protocolo; }
    public String getMotivo() { return motivo; }
    public String getDescricao() { return descricao; }
    public LocalDateTime getDataHora() { return dataHora; }
    public StatusDenuncia getStatus() { return status; }
    public boolean isLida() { return lida; }
    public Cliente getDenunciante() { return denunciante; }
    public Produto getProdutoDenunciado() { return produtoDenunciado; }
    public Vendedor getVendedorDenunciado() { return vendedorDenunciado; }
}
