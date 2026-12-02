package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.StatusPagamento;
import br.com.ahoy.domain.enums.TipoPagamento;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Classe abstrata base para polimorfismo de pagamentos (UML Figura 3 / Seção 5.1).
 */
@Entity
@Table(name = "pagamentos")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Pagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusPagamento status = StatusPagamento.PENDENTE;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime dataHora;

    protected Pagamento() {
    }

    protected Pagamento(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException("Valor do pagamento deve ser maior que zero.");
        }
        this.valor = valor;
        this.status = StatusPagamento.PENDENTE;
        this.dataHora = LocalDateTime.now();
    }

    public abstract boolean processar();

    public abstract TipoPagamento getTipoPagamento();

    public abstract String getDetalhesResumo();

    protected void marcarAprovado() {
        this.status = StatusPagamento.APROVADO;
        this.dataHora = LocalDateTime.now();
    }

    protected void marcarRecusado() {
        this.status = StatusPagamento.RECUSADO;
        this.dataHora = LocalDateTime.now();
    }

    public void estornar() {
        if (this.status != StatusPagamento.APROVADO) {
            throw new RegraDeNegocioException("Apenas pagamentos aprovados podem ser estornados.");
        }
        this.status = StatusPagamento.ESTORNADO;
    }

    public Long getId() { return id; }
    public BigDecimal getValor() { return valor; }
    public StatusPagamento getStatus() { return status; }
    public LocalDateTime getDataHora() { return dataHora; }
}
