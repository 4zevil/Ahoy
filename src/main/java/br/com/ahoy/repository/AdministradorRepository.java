package br.com.ahoy.repository;

import br.com.ahoy.domain.enums.NivelAcesso;
import br.com.ahoy.domain.model.Administrador;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdministradorRepository extends JpaRepository<Administrador, Long> {
    boolean existsByNivelAcesso(NivelAcesso nivelAcesso);
}
