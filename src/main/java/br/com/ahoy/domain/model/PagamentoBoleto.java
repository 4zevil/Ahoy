package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.TipoPagamento;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

@Entity
@Table(name = "pagamentos_boleto")
@PrimaryKeyJoinColumn(name = "pagamento_id")
public class PagamentoBoleto extends Pagamento {

    @Column(name = "codigo_barras", nullable = false, length = 60)
    private String codigoBarras;

    @Column(nullable = false)
    private LocalDate vencimento;

    protected PagamentoBoleto() {
    }

    public PagamentoBoleto(BigDecimal valor) {
        super(valor);
        long sufixo = ThreadLocalRandom.current().nextLong(10000000000L, 99999999999L);
        this.codigoBarras = "34191.79001 01043.510047 91020.150008 5 " + sufixo;
        this.vencimento = LocalDate.now().plusDays(3);
    }

    @Override
    public boolean processar() {
        marcarAprovado();
        return true;
    }

    @Override
    public TipoPagamento getTipoPagamento() {
        return TipoPagamento.BOLETO;
    }

    @Override
    public String getDetalhesResumo() {
        return "Boleto (Vencimento: " + vencimento + ", Código: " + codigoBarras + ")";
    }

    public String getCodigoBarras() { return codigoBarras; }
    public LocalDate getVencimento() { return vencimento; }
}
