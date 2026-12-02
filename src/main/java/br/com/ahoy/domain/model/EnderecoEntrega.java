package br.com.ahoy.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Snapshot imutável do endereço utilizado no pedido (RN05 / RF17).
 */
@Embeddable
public class EnderecoEntrega {

    @Column(name = "entrega_logradouro", nullable = false, length = 150)
    private String logradouro;

    @Column(name = "entrega_numero", nullable = false, length = 20)
    private String numero;

    @Column(name = "entrega_complemento", length = 80)
    private String complemento;

    @Column(name = "entrega_bairro", nullable = false, length = 80)
    private String bairro;

    @Column(name = "entrega_cidade", nullable = false, length = 80)
    private String cidade;

    @Column(name = "entrega_uf", nullable = false, length = 2)
    private String uf;

    @Column(name = "entrega_cep", nullable = false, length = 8)
    private String cep;

    protected EnderecoEntrega() {
    }

    public EnderecoEntrega(String logradouro, String numero, String complemento, String bairro,
                           String cidade, String uf, String cep) {
        this.logradouro = logradouro;
        this.numero = numero;
        this.complemento = complemento == null ? "" : complemento;
        this.bairro = bairro;
        this.cidade = cidade;
        this.uf = uf;
        this.cep = cep;
    }

    public String formatar() {
        return logradouro + ", " + numero + (complemento == null || complemento.isEmpty() ? "" : " (" + complemento + ")")
                + " - " + bairro + ", " + cidade + "/" + uf + " - CEP " + cep;
    }

    public String getLogradouro() { return logradouro; }
    public String getNumero() { return numero; }
    public String getComplemento() { return complemento; }
    public String getBairro() { return bairro; }
    public String getCidade() { return cidade; }
    public String getUf() { return uf; }
    public String getCep() { return cep; }
}
