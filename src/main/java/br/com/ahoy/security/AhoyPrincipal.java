package br.com.ahoy.security;

import br.com.ahoy.domain.enums.NivelAcesso;

public record AhoyPrincipal(
        Long usuarioId,
        String email,
        String perfil,
        NivelAcesso nivelAcesso,
        String token
) {
}
