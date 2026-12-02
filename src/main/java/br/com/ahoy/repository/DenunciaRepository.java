package br.com.ahoy.repository;

import br.com.ahoy.domain.enums.StatusDenuncia;
import br.com.ahoy.domain.model.Denuncia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DenunciaRepository extends JpaRepository<Denuncia, Long> {

    Optional<Denuncia> findFirstByDenuncianteIdAndProdutoDenunciadoIdAndStatus(
            Long clienteId, Long produtoId, StatusDenuncia status);

    Optional<Denuncia> findFirstByDenuncianteIdAndVendedorDenunciadoIdAndStatus(
            Long clienteId, Long vendedorId, StatusDenuncia status);

    @Query("""
            SELECT d FROM Denuncia d
            JOIN FETCH d.denunciante den
            LEFT JOIN FETCH d.produtoDenunciado p
            LEFT JOIN FETCH d.vendedorDenunciado v
            WHERE den.id = :clienteId
            ORDER BY d.dataHora DESC
            """)
    List<Denuncia> findByDenuncianteIdOrderByDataHoraDesc(@Param("clienteId") Long clienteId);

    @Query("""
            SELECT d FROM Denuncia d
            JOIN FETCH d.denunciante den
            LEFT JOIN FETCH d.produtoDenunciado p
            LEFT JOIN FETCH d.vendedorDenunciado v
            WHERE d.id = :id
            """)
    Optional<Denuncia> findByIdComDetalhes(@Param("id") Long id);

    @Query("""
            SELECT d FROM Denuncia d
            JOIN FETCH d.denunciante den
            LEFT JOIN FETCH d.produtoDenunciado p
            LEFT JOIN FETCH d.vendedorDenunciado v
            WHERE (:status IS NULL OR d.status = :status)
              AND (:apenasProduto = false OR p IS NOT NULL)
              AND (:apenasVendedor = false OR v IS NOT NULL)
              AND (:inicio IS NULL OR d.dataHora >= :inicio)
              AND (:fim IS NULL OR d.dataHora <= :fim)
            ORDER BY d.dataHora DESC
            """)
    List<Denuncia> buscarComFiltros(
            @Param("status") StatusDenuncia status,
            @Param("apenasProduto") boolean apenasProduto,
            @Param("apenasVendedor") boolean apenasVendedor,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim
    );
}
