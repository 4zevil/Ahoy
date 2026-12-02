package br.com.ahoy.repository;

import br.com.ahoy.domain.enums.StatusConta;
import br.com.ahoy.domain.enums.StatusProduto;
import br.com.ahoy.domain.model.Produto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ProdutoRepository extends JpaRepository<Produto, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Produto p WHERE p.id = :id")
    Optional<Produto> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT p FROM Produto p
            JOIN FETCH p.categoria c
            JOIN FETCH p.vendedor v
            WHERE p.status = :statusAtivo
              AND v.status = :contaAtiva
              AND c.ativa = true
              AND (:termo IS NULL OR LOWER(p.nome) LIKE LOWER(CONCAT('%', :termo, '%'))
                   OR LOWER(p.descricao) LIKE LOWER(CONCAT('%', :termo, '%')))
              AND (:categoriaId IS NULL OR c.id = :categoriaId)
              AND (:precoMin IS NULL OR p.preco >= :precoMin)
              AND (:precoMax IS NULL OR p.preco <= :precoMax)
              AND (:apenasEmEstoque = false OR p.estoque > 0)
            ORDER BY p.id DESC
            """)
    List<Produto> buscarPublicos(
            @Param("termo") String termo,
            @Param("categoriaId") Long categoriaId,
            @Param("precoMin") BigDecimal precoMin,
            @Param("precoMax") BigDecimal precoMax,
            @Param("apenasEmEstoque") boolean apenasEmEstoque,
            @Param("statusAtivo") StatusProduto statusAtivo,
            @Param("contaAtiva") StatusConta contaAtiva
    );

    @Query("""
            SELECT p FROM Produto p
            JOIN FETCH p.categoria c
            JOIN FETCH p.vendedor v
            WHERE p.id = :id
            """)
    Optional<Produto> findDetalheById(@Param("id") Long id);

    List<Produto> findByVendedorIdOrderByIdDesc(Long vendedorId);

    @Query("""
            SELECT p FROM Produto p
            JOIN FETCH p.categoria c
            JOIN FETCH p.vendedor v
            WHERE p.status = :statusAtivo
              AND v.status = :contaAtiva
              AND c.ativa = true
              AND c.id = :categoriaId
              AND p.id <> :produtoId
            ORDER BY p.id DESC
            """)
    List<Produto> buscarRelacionados(
            @Param("categoriaId") Long categoriaId,
            @Param("produtoId") Long produtoId,
            @Param("statusAtivo") StatusProduto statusAtivo,
            @Param("contaAtiva") StatusConta contaAtiva
    );
}
