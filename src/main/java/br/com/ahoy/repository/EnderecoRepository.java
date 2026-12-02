package br.com.ahoy.repository;

import br.com.ahoy.domain.model.Endereco;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EnderecoRepository extends JpaRepository<Endereco, Long> {
    List<Endereco> findByClienteIdOrderByIdDesc(Long clienteId);
    Optional<Endereco> findByIdAndClienteId(Long id, Long clienteId);
}
