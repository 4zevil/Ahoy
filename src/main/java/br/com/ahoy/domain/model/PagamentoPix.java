package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.TipoPagamento;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "pagamentos_pix")
@PrimaryKeyJoinColumn(name = "pagamento_id")
public class PagamentoPix extends Pagamento {

    @Column(name = "chave_ou_codigo", nullable = false, length = 150)
    private String chaveOuCodigo;

    protected PagamentoPix() {
    }

    public PagamentoPix(BigDecimal valor) {
        super(valor);
        this.chaveOuCodigo = "00020126360014BR.GOV.BCB.PIX0114AHOY" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    @Override
    public boolean processar() {
        marcarAprovado();
        return true;
    }

    @Override
    public TipoPagamento getTipoPagamento() {
        return TipoPagamento.PIX;
    }

    @Override
    public String getDetalhesResumo() {
        return "PIX (Código: " + chaveOuCodigo + ")";
    }

    public String getChaveOuCodigo() { return chaveOuCodigo; }
}
