package br.com.ahoy.domain.model;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "clientes")
@PrimaryKeyJoinColumn(name = "usuario_id")
public class Cliente extends Usuario {

    @OneToOne(mappedBy = "cliente", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Carrinho carrinho;

    @OneToMany(mappedBy = "cliente", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Endereco> enderecos = new ArrayList<>();

    @OneToMany(mappedBy = "cliente")
    private List<Pedido> pedidos = new ArrayList<>();

    protected Cliente() {
    }

    public Cliente(String nome, String email, String senhaHash, String cpf, String telefone) {
        super(nome, email, senhaHash, cpf, telefone);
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

    public Carrinho getCarrinho() { return carrinho; }
    public List<Endereco> getEnderecos() { return Collections.unmodifiableList(enderecos); }
    public List<Pedido> getPedidos() { return Collections.unmodifiableList(pedidos); }
}
