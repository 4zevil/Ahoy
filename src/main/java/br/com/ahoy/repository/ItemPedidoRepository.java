package br.com.ahoy.repository;

import br.com.ahoy.domain.enums.StatusPedido;
import br.com.ahoy.domain.model.ItemPedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ItemPedidoRepository extends JpaRepository<ItemPedido, Long> {
    boolean existsByProdutoId(Long produtoId);

    @Query("""
            SELECT i FROM ItemPedido i
            JOIN FETCH i.pedido ped
            JOIN FETCH i.produto prod
            JOIN FETCH ped.cliente cli
            WHERE prod.vendedor.id = :vendedorId
              AND (:statusPedido IS NULL OR ped.status = :statusPedido)
              AND (:produtoId IS NULL OR prod.id = :produtoId)
              AND (:inicio IS NULL OR ped.dataHora >= :inicio)
              AND (:fim IS NULL OR ped.dataHora <= :fim)
            ORDER BY ped.dataHora DESC
            """)
    List<ItemPedido> buscarVendasDoVendedor(
            @Param("vendedorId") Long vendedorId,
            @Param("statusPedido") StatusPedido statusPedido,
            @Param("produtoId") Long produtoId,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim
    );
}
