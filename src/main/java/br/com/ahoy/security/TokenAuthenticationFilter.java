package br.com.ahoy.security;

import br.com.ahoy.domain.enums.NivelAcesso;
import br.com.ahoy.domain.model.Administrador;
import br.com.ahoy.domain.model.SessaoToken;
import br.com.ahoy.domain.model.Usuario;
import br.com.ahoy.repository.SessaoTokenRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    private final SessaoTokenRepository sessaoTokenRepository;

    public TokenAuthenticationFilter(SessaoTokenRepository sessaoTokenRepository) {
        this.sessaoTokenRepository = sessaoTokenRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            if (!token.isEmpty()) {
                sessaoTokenRepository.findByTokenComUsuario(token)
                        .filter(SessaoToken::estaValido)
                        .ifPresent(sessao -> autenticarContexto(sessao.getUsuario(), token));
            }
        }
        filterChain.doFilter(request, response);
    }

    private void autenticarContexto(Usuario usuario, String token) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + usuario.getTipoPerfil()));

        NivelAcesso nivel = null;
        if (usuario instanceof Administrador admin) {
            nivel = admin.getNivelAcesso();
            if (nivel == NivelAcesso.MASTER) {
                authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN_MASTER"));
            }
        }

        AhoyPrincipal principal = new AhoyPrincipal(
                usuario.getId(),
                usuario.getEmail(),
                usuario.getTipoPerfil(),
                nivel,
                token
        );
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
