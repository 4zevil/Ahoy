package br.com.ahoy.domain.model;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.*;

@Entity
@Table(name = "categorias")
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String nome;

    @Column(length = 255)
    private String descricao;

    @Column(nullable = false)
    private boolean ativa = true;

    protected Categoria() {
    }

    public Categoria(String nome, String descricao) {
        if (Validacao.vazio(nome)) {
            throw new RegraDeNegocioException("Nome da categoria é obrigatório.");
        }
        this.nome = nome.trim();
        this.descricao = descricao == null ? "" : descricao.trim();
        this.ativa = true;
    }

    public void atualizar(String nome, String descricao) {
        if (Validacao.vazio(nome)) {
            throw new RegraDeNegocioException("Nome da categoria é obrigatório.");
        }
        this.nome = nome.trim();
        this.descricao = descricao == null ? "" : descricao.trim();
    }

    public void ativar() { this.ativa = true; }
    public void desativar() { this.ativa = false; }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getDescricao() { return descricao; }
    public boolean isAtiva() { return ativa; }
}
