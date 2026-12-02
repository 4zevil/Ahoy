package br.com.ahoy.repository;

import br.com.ahoy.domain.model.Carrinho;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CarrinhoRepository extends JpaRepository<Carrinho, Long> {
    @Query("SELECT DISTINCT c FROM Carrinho c LEFT JOIN FETCH c.itens i LEFT JOIN FETCH i.produto p LEFT JOIN FETCH p.vendedor WHERE c.cliente.id = :clienteId")
    Optional<Carrinho> findByClienteIdWithItens(@Param("clienteId") Long clienteId);

    @Modifying
    @Query("DELETE FROM ItemCarrinho i WHERE i.produto.id = :produtoId")
    void removerProdutoDeTodosCarrinhos(@Param("produtoId") Long produtoId);
}
