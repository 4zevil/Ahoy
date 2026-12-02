package br.com.ahoy.domain.model;

import br.com.ahoy.domain.enums.NivelAcesso;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import jakarta.persistence.*;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "administradores")
@PrimaryKeyJoinColumn(name = "usuario_id")
public class Administrador extends Usuario {

    @Enumerated(EnumType.STRING)
    @Column(name = "nivel_acesso", nullable = false, length = 20)
    private NivelAcesso nivelAcesso = NivelAcesso.COMUM;

    protected Administrador() {
    }

    public Administrador(String nome, String email, String senhaHash, NivelAcesso nivelAcesso) {
        super(nome, email, senhaHash, null, null);
        if (nivelAcesso == null) {
            throw new RegraDeNegocioException("Nível de acesso é obrigatório.");
        }
        this.nivelAcesso = nivelAcesso;
    }

    @Override
    protected boolean exigeCpfETelefone() {
        return false;
    }

    @Override
    public String getTipoPerfil() {
        return "ADMIN";
    }

    /** RN13: Somente um Administrador Master pode cadastrar administradores (Seção 5.2). */
    private boolean ehMaster() {
        return this.nivelAcesso == NivelAcesso.MASTER;
    }

    public void exigirMaster() {
        if (!ehMaster()) {
            throw new RegraDeNegocioException(
                    "Ação não permitida para o seu nível de acesso (RN13 / UC010).", HttpStatus.FORBIDDEN);
        }
    }

    public Administrador criarNovoAdministrador(String nome, String email, String senhaHashTemporaria, NivelAcesso nivel) {
        exigirMaster();
        Administrador novo = new Administrador(nome, email, senhaHashTemporaria, nivel);
        novo.gerarTokenAtivacao(24);
        return novo;
    }

    public NivelAcesso getNivelAcesso() { return nivelAcesso; }
}
