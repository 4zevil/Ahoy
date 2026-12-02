package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.TipoPagamento;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.*;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

/**
 * UC017 / RNF03: Valida cartão (Luhn, validade, CVV) sem nunca persistir o CVV
 * e armazenando apenas o número mascarado.
 */
@Entity
@Table(name = "pagamentos_cartao")
@PrimaryKeyJoinColumn(name = "pagamento_id")
public class PagamentoCartao extends Pagamento {

    @Column(name = "numero_mascarado", nullable = false, length = 30)
    private String numeroMascarado;

    @Column(nullable = false, length = 120)
    private String titular;

    @Column(nullable = false, length = 10)
    private String validade;

    @Column(nullable = false, length = 30)
    private String bandeira;

    /** Campos transitórios em memória apenas para validação/simulação antes do persist (nunca gravados no banco). */
    @Transient
    private boolean validoParaProcessamento;

    @Transient
    private boolean simularRecusa;

    protected PagamentoCartao() {
    }

    public PagamentoCartao(BigDecimal valor, String numeroCartaoPuro, String titular, String validade, String cvv) {
        super(valor);
        validarCartao(numeroCartaoPuro, titular, validade, cvv);
        String digitos = Validacao.soDigitos(numeroCartaoPuro);
        this.numeroMascarado = "**** **** **** " + digitos.substring(digitos.length() - 4);
        this.titular = titular.trim().toUpperCase();
        this.validade = validade.trim();
        this.bandeira = Validacao.detectarBandeira(digitos);
        this.validoParaProcessamento = true;
        this.simularRecusa = "RECUSADO".equalsIgnoreCase(this.titular);
    }

    public final boolean validarCartao(String numeroCartaoPuro, String titular, String validade, String cvv) {
        if (Validacao.vazio(titular) || titular.trim().length() < 3) {
            throw new RegraDeNegocioException("Titular do cartão é obrigatório.");
        }
        String digitos = Validacao.soDigitos(numeroCartaoPuro);
        if (!Validacao.luhn(digitos)) {
            throw new RegraDeNegocioException("Número de cartão inválido (UC017).");
        }
        if (!Validacao.validadeCartaoNaoVencida(validade)) {
            throw new RegraDeNegocioException("Cartão vencido ou validade inválida (use MM/AA).");
        }
        if (!Validacao.cvvValido(cvv)) {
            throw new RegraDeNegocioException("CVV inválido (informe 3 ou 4 dígitos).");
        }
        return true;
    }

    @Override
    public boolean processar() {
        if (!validoParaProcessamento || simularRecusa) {
            marcarRecusado();
            return false;
        }
        marcarAprovado();
        return true;
    }

    public void exigirAprovacao() {
        if (!processar()) {
            throw new RegraDeNegocioException("Transação recusada pela operadora simulada.", HttpStatus.UNPROCESSABLE_ENTITY);
        }
    }

    @Override
    public TipoPagamento getTipoPagamento() {
        return TipoPagamento.CARTAO;
    }

    @Override
    public String getDetalhesResumo() {
        return "Cartão " + bandeira + " (" + numeroMascarado + ")";
    }

    public String getNumeroMascarado() { return numeroMascarado; }
    public String getTitular() { return titular; }
    public String getValidade() { return validade; }
    public String getBandeira() { return bandeira; }
}
