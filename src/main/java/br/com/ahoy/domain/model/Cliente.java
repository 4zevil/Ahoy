package br.com.ahoy.domain.model;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import jakarta.persistence.*;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "clientes")
@PrimaryKeyJoinColumn(name = "usuario_id")
public class Cliente extends Usuario {

    public static final BigDecimal SALDO_INICIAL_PADRAO = new BigDecimal("1000.00");

    @Column(name = "saldo", nullable = false, precision = 12, scale = 2,
            columnDefinition = "DECIMAL(12,2) NOT NULL DEFAULT 1000.00")
    private BigDecimal saldo = SALDO_INICIAL_PADRAO;

    @OneToOne(mappedBy = "cliente", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Carrinho carrinho;

    @OneToMany(mappedBy = "cliente", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Endereco> enderecos = new ArrayList<>();

    @OneToMany(mappedBy = "cliente")
    private List<Pedido> pedidos = new ArrayList<>();

    protected Cliente() {
    }

    public Cliente(String nome, String email, String senhaHash, String cpf, String telefone) {
        this(nome, email, senhaHash, cpf, telefone, SALDO_INICIAL_PADRAO);
    }

    public Cliente(String nome, String email, String senhaHash, String cpf, String telefone, BigDecimal saldoInicial) {
        super(nome, email, senhaHash, cpf, telefone);
        definirSaldo(saldoInicial);
    }

    @Override
    public String getTipoPerfil() {
        return "CLIENTE";
    }

    public Carrinho obterOuCriarCarrinho() {
        if (this.carrinho == null) {
            this.carrinho = new Carrinho(this);
        }
        return this.carrinho;
    }

    public void cadastrarEndereco(Endereco endereco) {
        if (endereco == null) {
            throw new RegraDeNegocioException("Endereço é obrigatório.");
        }
        endereco.vincularCliente(this);
        this.enderecos.add(endereco);
    }

    public boolean temSaldoSuficiente(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) < 0) {
            return false;
        }
        return getSaldo().compareTo(valor) >= 0;
    }

    public void exigirSaldoSuficiente(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException("Valor da compra deve ser maior que zero.");
        }
        if (!temSaldoSuficiente(valor)) {
            throw new RegraDeNegocioException(
                    String.format("Saldo insuficiente na conta. Disponível: R$ %.2f; valor da compra: R$ %.2f.",
                            getSaldo(), valor),
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
    }

    public void debitarSaldo(BigDecimal valor) {
        exigirSaldoSuficiente(valor);
        this.saldo = getSaldo().subtract(valor).setScale(2, RoundingMode.HALF_UP);
    }

    public void creditarSaldo(BigDecimal valor) {
        if (valor != null && valor.compareTo(BigDecimal.ZERO) > 0) {
            this.saldo = getSaldo().add(valor).setScale(2, RoundingMode.HALF_UP);
        }
    }

    public void definirSaldo(BigDecimal novoSaldo) {
        if (novoSaldo == null || novoSaldo.compareTo(BigDecimal.ZERO) < 0) {
            throw new RegraDeNegocioException("O saldo do cliente deve ser maior ou igual a zero.");
        }
        this.saldo = novoSaldo.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getSaldo() { return saldo != null ? saldo : BigDecimal.ZERO; }
    public Carrinho getCarrinho() { return carrinho; }
    public List<Endereco> getEnderecos() { return Collections.unmodifiableList(enderecos); }
    public List<Pedido> getPedidos() { return Collections.unmodifiableList(pedidos); }
}
