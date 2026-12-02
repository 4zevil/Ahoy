package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.StatusConta;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import jakarta.persistence.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Classe abstrata base para Cliente, Vendedor e Administrador (UML Figura 1 / Seção 5.1).
 * Mantém senhaHash encapsulada sem getter público (Seção 5.2 / RNF02).
 */
@Entity
@Table(name = "usuarios")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 120)
    private String senhaHash;

    @Column(unique = true, length = 14)
    private String cpf;

    @Column(length = 20)
    private String telefone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusConta status = StatusConta.PENDENTE;

    @Column(name = "motivo_suspensao", length = 500)
    private String motivoSuspensao;

    @Column(name = "token_ativacao", length = 100)
    private String tokenAtivacao;

    @Column(name = "token_expiracao")
    private LocalDateTime tokenExpiracao;

    protected Usuario() {
    }

    protected Usuario(String nome, String email, String senhaHash, String cpf, String telefone) {
        this.nome = nome == null ? "" : nome.trim();
        this.email = email == null ? "" : email.trim().toLowerCase();
        this.senhaHash = senhaHash;
        this.cpf = Validacao.vazio(cpf) ? null : Validacao.soDigitos(cpf);
        this.telefone = Validacao.vazio(telefone) ? null : Validacao.soDigitos(telefone);
        this.status = StatusConta.PENDENTE;
        validarDadosCadastrais();
    }

    /** Validação protegida reutilizada pelas subclasses no cadastro (UML Seção 5.2). */
    protected void validarDadosCadastrais() {
        if (Validacao.vazio(this.nome) || this.nome.length() < 2) {
            throw new RegraDeNegocioException("Nome completo é obrigatório (mínimo 2 caracteres).");
        }
        if (!Validacao.emailValido(this.email)) {
            throw new RegraDeNegocioException("E-mail inválido.");
        }
        if (Validacao.vazio(this.senhaHash)) {
            throw new RegraDeNegocioException("Senha é obrigatória.");
        }
        if (exigeCpfETelefone()) {
            if (!Validacao.cpfValido(this.cpf)) {
                throw new RegraDeNegocioException("CPF inválido.");
            }
            if (!Validacao.telefoneValido(this.telefone)) {
                throw new RegraDeNegocioException("Telefone inválido (informe DDD + número).");
            }
        }
    }

    protected boolean exigeCpfETelefone() {
        return true;
    }

    public abstract String getTipoPerfil();

    public boolean conferirSenha(String senhaPura, PasswordEncoder encoder) {
        if (Validacao.vazio(senhaPura) || Validacao.vazio(this.senhaHash)) {
            return false;
        }
        return encoder.matches(senhaPura, this.senhaHash);
    }

    public boolean autenticar(String emailInformado, String senhaPura, PasswordEncoder encoder) {
        if (Validacao.vazio(emailInformado) || !this.email.equalsIgnoreCase(emailInformado.trim())) {
            return false;
        }
        return estaAtivo() && conferirSenha(senhaPura, encoder);
    }

    public void alterarSenha(String senhaAtual, String novaSenhaPura, PasswordEncoder encoder) {
        if (!conferirSenha(senhaAtual, encoder)) {
            throw new RegraDeNegocioException("Senha atual incorreta.", HttpStatus.UNAUTHORIZED);
        }
        if (!Validacao.senhaForte(novaSenhaPura)) {
            throw new RegraDeNegocioException("A nova senha deve ter pelo menos 6 caracteres, com letra e número.");
        }
        this.senhaHash = encoder.encode(novaSenhaPura);
    }

    public String gerarTokenAtivacao(int horasValidade) {
        this.tokenAtivacao = UUID.randomUUID().toString();
        this.tokenExpiracao = LocalDateTime.now().plusHours(horasValidade);
        return this.tokenAtivacao;
    }

    public void ativarComToken(String token, String novaSenhaHashOpcional) {
        if (this.status == StatusConta.SUSPENSA) {
            throw new RegraDeNegocioException("Conta suspensa não pode ser ativada por link.", HttpStatus.FORBIDDEN);
        }
        if (this.status == StatusConta.ATIVA) {
            return;
        }
        if (Validacao.vazio(token) || !token.equals(this.tokenAtivacao)) {
            throw new RegraDeNegocioException("Token de ativação inválido.");
        }
        if (this.tokenExpiracao == null || LocalDateTime.now().isAfter(this.tokenExpiracao)) {
            throw new RegraDeNegocioException("Link de confirmação expirado. Solicite o reenvio.", HttpStatus.GONE);
        }
        if (!Validacao.vazio(novaSenhaHashOpcional)) {
            this.senhaHash = novaSenhaHashOpcional;
        }
        this.status = StatusConta.ATIVA;
        this.tokenAtivacao = null;
        this.tokenExpiracao = null;
    }

    public void ativarDireto() {
        this.status = StatusConta.ATIVA;
        this.tokenAtivacao = null;
        this.tokenExpiracao = null;
    }

    /** RN15: Toda suspensão exige um motivo. */
    public void suspender(String motivo) {
        if (this.status == StatusConta.SUSPENSA) {
            throw new RegraDeNegocioException("A conta já está suspensa.");
        }
        if (Validacao.vazio(motivo)) {
            throw new RegraDeNegocioException("O motivo da suspensão é obrigatório (RN15).");
        }
        this.status = StatusConta.SUSPENSA;
        this.motivoSuspensao = motivo.trim();
    }

    public void reativar() {
        if (this.status != StatusConta.SUSPENSA) {
            throw new RegraDeNegocioException("Apenas contas suspensas podem ser reativadas.");
        }
        this.status = StatusConta.ATIVA;
        this.motivoSuspensao = null;
    }

    public boolean estaAtivo() {
        return this.status == StatusConta.ATIVA;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    public String getCpf() { return cpf; }
    public String getTelefone() { return telefone; }
    public StatusConta getStatus() { return status; }
    public String getMotivoSuspensao() { return motivoSuspensao; }
    public String getTokenAtivacao() { return tokenAtivacao; }
    public LocalDateTime getTokenExpiracao() { return tokenExpiracao; }

    public void setNome(String nome) {
        if (Validacao.vazio(nome) || nome.trim().length() < 2) {
            throw new RegraDeNegocioException("Nome inválido.");
        }
        this.nome = nome.trim();
    }
}
