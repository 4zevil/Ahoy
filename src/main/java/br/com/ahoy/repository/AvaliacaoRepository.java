package br.com.ahoy.repository;

import br.com.ahoy.domain.model.Avaliacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AvaliacaoRepository extends JpaRepository<Avaliacao, Long> {

    @Query("SELECT a FROM Avaliacao a JOIN FETCH a.cliente WHERE a.produto.id = :produtoId ORDER BY a.dataHora DESC")
    List<Avaliacao> findByProdutoIdComCliente(@Param("produtoId") Long produtoId);

    boolean existsByClienteIdAndProdutoIdAndPedidoId(Long clienteId, Long produtoId, Long pedidoId);

    @Query("SELECT AVG(a.nota) FROM Avaliacao a WHERE a.produto.id = :produtoId")
    Double calcularMediaPorProduto(@Param("produtoId") Long produtoId);

    long countByProdutoId(Long produtoId);
}
