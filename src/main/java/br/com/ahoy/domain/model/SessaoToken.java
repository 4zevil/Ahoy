package br.com.ahoy.domain.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Token de sessão autenticado para permitir encerramento de sessão real (RF04).
 */
@Entity
@Table(name = "sessoes_token")
public class SessaoToken {

    @Id
    @Column(length = 80)
    private String token;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    @Column(name = "expira_em", nullable = false)
    private LocalDateTime expiraEm;

    @Column(nullable = false)
    private boolean revogado = false;

    protected SessaoToken() {
    }

    public SessaoToken(Usuario usuario, int horasValidade) {
        this.token = UUID.randomUUID().toString();
        this.usuario = usuario;
        this.criadoEm = LocalDateTime.now();
        this.expiraEm = this.criadoEm.plusHours(horasValidade);
        this.revogado = false;
    }

    public boolean estaValido() {
        return !revogado && LocalDateTime.now().isBefore(expiraEm) && usuario.estaAtivo();
    }

    public void revogar() {
        this.revogado = true;
    }

    public String getToken() { return token; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public LocalDateTime getExpiraEm() { return expiraEm; }
    public boolean isRevogado() { return revogado; }
}
