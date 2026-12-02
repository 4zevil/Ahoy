package br.com.ahoy.repository;

import br.com.ahoy.domain.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {
    @Query("SELECT DISTINCT p FROM Pedido p JOIN FETCH p.pagamento LEFT JOIN FETCH p.notaFiscal LEFT JOIN FETCH p.itens i LEFT JOIN FETCH i.produto WHERE p.cliente.id = :clienteId ORDER BY p.dataHora DESC")
    List<Pedido> findByClienteIdComDetalhes(@Param("clienteId") Long clienteId);

    @Query("SELECT DISTINCT p FROM Pedido p JOIN FETCH p.cliente JOIN FETCH p.pagamento LEFT JOIN FETCH p.notaFiscal LEFT JOIN FETCH p.itens i LEFT JOIN FETCH i.produto prod LEFT JOIN FETCH prod.vendedor WHERE p.id = :id")
    Optional<Pedido> findByIdComDetalhes(@Param("id") Long id);
}
