package br.com.ahoy.domain.model;

import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * UC019 / RF19. Encapsula a conta bancária expondo apenas a versão mascarada (Seção 5.2).
 */
@Embeddable
public class DadosBancarios {

    @Column(name = "banco", length = 10)
    private String banco;

    @Column(name = "agencia", length = 10)
    private String agencia;

    @Column(name = "conta", length = 20)
    private String conta;

    @Column(name = "documento_titular", length = 14)
    private String documentoTitular;

    protected DadosBancarios() {
    }

    public DadosBancarios(String banco, String agencia, String conta, String documentoTitular) {
        this.banco = Validacao.soDigitos(banco);
        this.agencia = Validacao.soDigitos(agencia);
        this.conta = Validacao.soDigitos(conta);
        this.documentoTitular = Validacao.soDigitos(documentoTitular);
    }

    /** Validação simulada de formato (UC019 passo 3). */
    public boolean validar() {
        return banco != null && banco.length() == 3
                && agencia != null && agencia.length() == 4
                && conta != null && conta.length() >= 5 && conta.length() <= 12
                && Validacao.cpfOuCnpjValido(documentoTitular);
    }

    public String getContaMascarada() {
        if (conta == null || conta.length() < 2) {
            return "***";
        }
        return "*".repeat(conta.length() - 2) + conta.substring(conta.length() - 2);
    }

    public String getBanco() { return banco; }
    public String getAgencia() { return agencia; }

    boolean mesmoTitular(String cpfVendedor) {
        if (Validacao.vazio(cpfVendedor) || Validacao.vazio(documentoTitular)) {
            return false;
        }
        return Validacao.soDigitos(cpfVendedor).equals(this.documentoTitular);
    }

    public void validarContraVendedor(String cpfVendedor) {
        if (!validar()) {
            throw new RegraDeNegocioException(
                    "Dados bancários inválidos: informe banco (3 dígitos), agência (4 dígitos), conta (5 a 12 dígitos) e CPF/CNPJ válido.");
        }
        if (!mesmoTitular(cpfVendedor)) {
            throw new RegraDeNegocioException(
                    "O documento do titular deve ser o mesmo do vendedor cadastrado (UC019).");
        }
    }
}
