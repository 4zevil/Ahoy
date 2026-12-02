package br.com.ahoy.domain.model;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.*;

@Entity
@Table(name = "enderecos")
public class Endereco {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String logradouro;

    @Column(nullable = false, length = 20)
    private String numero;

    @Column(length = 80)
    private String complemento;

    @Column(nullable = false, length = 80)
    private String bairro;

    @Column(nullable = false, length = 80)
    private String cidade;

    @Column(nullable = false, length = 2)
    private String uf;

    @Column(nullable = false, length = 8)
    private String cep;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id")
    private Cliente cliente;

    protected Endereco() {
    }

    public Endereco(String logradouro, String numero, String complemento, String bairro,
                    String cidade, String uf, String cep) {
        if (Validacao.vazio(logradouro) || Validacao.vazio(numero) || Validacao.vazio(bairro) || Validacao.vazio(cidade)) {
            throw new RegraDeNegocioException("Endereço incompleto: logradouro, número, bairro e cidade são obrigatórios.");
        }
        if (!Validacao.ufValida(uf)) {
            throw new RegraDeNegocioException("UF inválida.");
        }
        if (!Validacao.cepValido(cep)) {
            throw new RegraDeNegocioException("CEP inválido (informe 8 dígitos).");
        }
        this.logradouro = logradouro.trim();
        this.numero = numero.trim();
        this.complemento = complemento == null ? "" : complemento.trim();
        this.bairro = bairro.trim();
        this.cidade = cidade.trim();
        this.uf = uf.trim().toUpperCase();
        this.cep = Validacao.soDigitos(cep);
    }

    void vincularCliente(Cliente cliente) {
        this.cliente = cliente;
    }

    public String formatar() {
        return logradouro + ", " + numero + (complemento.isEmpty() ? "" : " (" + complemento + ")")
                + " - " + bairro + ", " + cidade + "/" + uf + " - CEP " + cep;
    }

    public EnderecoEntrega paraSnapshot() {
        return new EnderecoEntrega(logradouro, numero, complemento, bairro, cidade, uf, cep);
    }

    public Long getId() { return id; }
    public String getLogradouro() { return logradouro; }
    public String getNumero() { return numero; }
    public String getComplemento() { return complemento; }
    public String getBairro() { return bairro; }
    public String getCidade() { return cidade; }
    public String getUf() { return uf; }
    public String getCep() { return cep; }
    public Cliente getCliente() { return cliente; }
}
