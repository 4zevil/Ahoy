package br.com.ahoy.domain.model;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "vendedores")
@PrimaryKeyJoinColumn(name = "usuario_id")
public class Vendedor extends Usuario {

    @Column(name = "nome_loja", nullable = false, length = 120)
    private String nomeLoja;

    @Embedded
    private DadosBancarios dadosBancarios;

    @Column(name = "dados_bancarios_validados", nullable = false)
    private boolean dadosBancariosValidados = false;

    @Column(name = "saldo_recebido", nullable = false, precision = 12, scale = 2)
    private BigDecimal saldoRecebido = BigDecimal.ZERO;

    @OneToMany(mappedBy = "vendedor")
    private List<Produto> produtos = new ArrayList<>();

    protected Vendedor() {
    }

    public Vendedor(String nome, String nomeLoja, String email, String senhaHash, String cpf, String telefone) {
        super(nome, email, senhaHash, cpf, telefone);
        if (Validacao.vazio(nomeLoja) || nomeLoja.trim().length() < 2) {
            throw new RegraDeNegocioException("Nome da loja é obrigatório (mínimo 2 caracteres).");
        }
        this.nomeLoja = nomeLoja.trim();
    }

    @Override
    public String getTipoPerfil() {
        return "VENDEDOR";
    }

    public void atualizarDadosBancarios(DadosBancarios novosDados) {
        if (novosDados == null) {
            throw new RegraDeNegocioException("Dados bancários são obrigatórios.");
        }
        novosDados.validarContraVendedor(getCpf());
        this.dadosBancarios = novosDados;
        this.dadosBancariosValidados = true;
    }

    public void exigirDadosBancariosValidados() {
        if (!this.dadosBancariosValidados || this.dadosBancarios == null) {
            throw new RegraDeNegocioException(
                    "Valide seus dados bancários antes de cadastrar produtos (UC019 / RF19).");
        }
    }

    public void creditarSaldo(BigDecimal valor) {
        if (valor != null && valor.compareTo(BigDecimal.ZERO) > 0) {
            this.saldoRecebido = this.saldoRecebido.add(valor);
        }
    }

    public void estornarSaldo(BigDecimal valor) {
        if (valor != null && valor.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal novo = this.saldoRecebido.subtract(valor);
            this.saldoRecebido = novo.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : novo;
        }
    }

    public String getNomeLoja() { return nomeLoja; }
    public DadosBancarios getDadosBancarios() { return dadosBancarios; }
    public boolean isDadosBancariosValidados() { return dadosBancariosValidados; }
    public BigDecimal getSaldoRecebido() { return saldoRecebido; }
    public List<Produto> getProdutos() { return Collections.unmodifiableList(produtos); }
}
