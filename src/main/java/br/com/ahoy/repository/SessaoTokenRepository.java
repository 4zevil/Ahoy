package br.com.ahoy.repository;

import br.com.ahoy.domain.model.SessaoToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SessaoTokenRepository extends JpaRepository<SessaoToken, String> {
    @Query("SELECT s FROM SessaoToken s JOIN FETCH s.usuario WHERE s.token = :token")
    Optional<SessaoToken> findByTokenComUsuario(@Param("token") String token);
}
