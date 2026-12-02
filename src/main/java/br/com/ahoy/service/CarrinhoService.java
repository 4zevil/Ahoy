package br.com.ahoy.service;

import br.com.ahoy.domain.enums.StatusProduto;
import br.com.ahoy.domain.model.Carrinho;
import br.com.ahoy.domain.model.Cliente;
import br.com.ahoy.domain.model.ItemCarrinho;
import br.com.ahoy.domain.model.Produto;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.PedidoDtos;
import br.com.ahoy.repository.CarrinhoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Gerencia o carrinho de compras persistente do cliente (RF11, RF12, RN03, RN12, UC004).
 */
@Service
public class CarrinhoService {

    private final SharedLookupService sharedLookupService;
    private final CarrinhoRepository carrinhoRepository;

    public CarrinhoService(SharedLookupService sharedLookupService,
                           CarrinhoRepository carrinhoRepository) {
        this.sharedLookupService = sharedLookupService;
        this.carrinhoRepository = carrinhoRepository;
    }

    @Transactional
    public PedidoDtos.CarrinhoResponse obterCarrinho() {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Carrinho carrinho = obterOuCriarCarrinho(cliente);
        return toCarrinhoResponse(carrinho, cliente);
    }

    @Transactional
    public PedidoDtos.CarrinhoResponse adicionarItem(PedidoDtos.ItemCarrinhoRequest req) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Carrinho carrinho = obterOuCriarCarrinho(cliente);
        Produto produto = sharedLookupService.obterProduto(req.produtoId());
        carrinho.adicionarItem(produto, req.quantidade());
        Carrinho salvo = carrinhoRepository.save(carrinho);
        return toCarrinhoResponse(salvo, cliente);
    }

    @Transactional
    public PedidoDtos.CarrinhoResponse alterarQuantidade(Long produtoId, int quantidade) {
        if (quantidade < 0) {
            throw new RegraDeNegocioException("Quantidade não pode ser negativa.");
        }
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Carrinho carrinho = obterOuCriarCarrinho(cliente);
        carrinho.alterarQuantidade(produtoId, quantidade);
        Carrinho salvo = carrinhoRepository.save(carrinho);
        return toCarrinhoResponse(salvo, cliente);
    }

    @Transactional
    public PedidoDtos.CarrinhoResponse removerItem(Long produtoId) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Carrinho carrinho = obterOuCriarCarrinho(cliente);
        carrinho.removerItem(produtoId);
        Carrinho salvo = carrinhoRepository.save(carrinho);
        return toCarrinhoResponse(salvo, cliente);
    }

    @Transactional
    public PedidoDtos.CarrinhoResponse limparCarrinho() {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Carrinho carrinho = obterOuCriarCarrinho(cliente);
        carrinho.limpar();
        Carrinho salvo = carrinhoRepository.save(carrinho);
        return toCarrinhoResponse(salvo, cliente);
    }

    private Carrinho obterOuCriarCarrinho(Cliente cliente) {
        return carrinhoRepository.findByClienteIdWithItens(cliente.getId())
                .orElseGet(() -> carrinhoRepository.save(cliente.obterOuCriarCarrinho()));
    }

    private PedidoDtos.CarrinhoResponse toCarrinhoResponse(Carrinho carrinho, Cliente cliente) {
        List<PedidoDtos.ItemCarrinhoResponse> itens = carrinho.getItens().stream()
                .map(this::toItemCarrinhoResponse)
                .toList();
        boolean possuiIndisponiveis = itens.stream().anyMatch(item -> !item.disponivel());
        BigDecimal valorTotal = carrinho.calcularTotal();
        BigDecimal saldoDisponivel = cliente.getSaldo();
        boolean saldoSuficiente = cliente.temSaldoSuficiente(valorTotal);
        return new PedidoDtos.CarrinhoResponse(
                carrinho.getId(),
                itens,
                valorTotal,
                possuiIndisponiveis,
                saldoDisponivel,
                saldoSuficiente
        );
    }

    private PedidoDtos.ItemCarrinhoResponse toItemCarrinhoResponse(ItemCarrinho item) {
        Produto produto = item.getProduto();
        boolean disponivel = produto.estaDisponivelParaCompra() && produto.temEstoque(item.getQuantidade());
        String motivo = disponivel ? null : resolverMotivoIndisponibilidade(produto, item.getQuantidade());
        return new PedidoDtos.ItemCarrinhoResponse(
                produto.getId(),
                produto.getNome(),
                produto.getFotoUrl(),
                produto.getPreco(),
                item.getQuantidade(),
                produto.getEstoque(),
                item.calcularSubtotal(),
                disponivel,
                motivo
        );
    }

    private String resolverMotivoIndisponibilidade(Produto produto, int quantidadeSolicitada) {
        if (produto.getStatus() == StatusProduto.SUSPENSO) {
            return "Produto suspenso pela administração.";
        }
        if (produto.getStatus() == StatusProduto.INATIVO) {
            return "Produto desativado pelo vendedor.";
        }
        if (produto.getVendedor() != null && !produto.getVendedor().estaAtivo()) {
            return "Vendedor indisponível no momento.";
        }
        if (produto.getCategoria() != null && !produto.getCategoria().isAtiva()) {
            return "Categoria do produto desativada.";
        }
        if (produto.getEstoque() <= 0) {
            return "Produto esgotado.";
        }
        return "Quantidade solicitada (" + quantidadeSolicitada + ") excede o estoque disponível (" + produto.getEstoque() + ").";
    }
}
