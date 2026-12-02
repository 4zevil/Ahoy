package br.com.ahoy.repository;

import br.com.ahoy.domain.model.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {
    List<Categoria> findByAtivaTrueOrderByNomeAsc();
    List<Categoria> findAllByOrderByNomeAsc();
    boolean existsByNomeIgnoreCase(String nome);
}
