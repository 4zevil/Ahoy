package br.com.ahoy.service;

import br.com.ahoy.domain.model.*;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.dto.PedidoDtos;
import br.com.ahoy.repository.CarrinhoRepository;
import br.com.ahoy.repository.EnderecoRepository;
import br.com.ahoy.repository.PedidoRepository;
import br.com.ahoy.repository.ProdutoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Gerencia o checkout atômico, histórico, nota fiscal e cancelamento de pedidos
 * (UC003, UC018, RN03-RN07, RN12, RF13-RF17, RF24, RNF06).
 */
@Service
public class PedidoService {

    private final SharedLookupService sharedLookupService;
    private final CarrinhoRepository carrinhoRepository;
    private final EnderecoRepository enderecoRepository;
    private final ProdutoRepository produtoRepository;
    private final PedidoRepository pedidoRepository;
    private final PagamentoService pagamentoService;
    private final PasswordEncoder passwordEncoder;

    public PedidoService(SharedLookupService sharedLookupService,
                         CarrinhoRepository carrinhoRepository,
                         EnderecoRepository enderecoRepository,
                         ProdutoRepository produtoRepository,
                         PedidoRepository pedidoRepository,
                         PagamentoService pagamentoService,
                         PasswordEncoder passwordEncoder) {
        this.sharedLookupService = sharedLookupService;
        this.carrinhoRepository = carrinhoRepository;
        this.enderecoRepository = enderecoRepository;
        this.produtoRepository = produtoRepository;
        this.pedidoRepository = pedidoRepository;
        this.pagamentoService = pagamentoService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(rollbackFor = Exception.class)
    public PedidoDtos.PedidoResponse finalizarCompra(PedidoDtos.FinalizarCompraRequest req) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();

        if (!cliente.conferirSenha(req.senhaConfirmacao(), passwordEncoder)) {
            throw new RegraDeNegocioException("Senha de confirmação incorreta.", HttpStatus.UNAUTHORIZED);
        }

        Carrinho carrinho = carrinhoRepository.findByClienteIdWithItens(cliente.getId()).orElse(null);
        if (carrinho == null || carrinho.estaVazio()) {
            throw new RegraDeNegocioException("Não é possível finalizar um pedido vazio (RN04).");
        }

        Endereco endereco = enderecoRepository.findByIdAndClienteId(req.enderecoId(), cliente.getId())
                .orElseThrow(() -> new RegraDeNegocioException(
                        "Endereço de entrega não encontrado. Cadastre um endereço antes de finalizar a compra (UC003 / RF17)."));

        // Lock pessimista em ordem determinística para evitar deadlocks sob concorrência (RNF06).
        List<ItemCarrinho> itensOrdenados = carrinho.getItens().stream()
                .sorted(Comparator.comparing(ic -> ic.getProduto().getId()))
                .toList();
        Map<Long, Produto> produtosTravados = new HashMap<>();
        for (ItemCarrinho item : itensOrdenados) {
            Long produtoId = item.getProduto().getId();
            Produto produto = produtoRepository.findByIdForUpdate(produtoId)
                    .orElseThrow(() -> new RegraDeNegocioException("Produto não encontrado.", HttpStatus.NOT_FOUND));
            if (!produto.estaDisponivelParaCompra() || !produto.temEstoque(item.getQuantidade())) {
                throw new RegraDeNegocioException(
                        "Item '" + produto.getNome() + "' fora de estoque ou indisponível.");
            }
            produtosTravados.put(produtoId, produto);
        }

        BigDecimal valorTotal = carrinho.getItens().stream()
                .map(ic -> produtosTravados.get(ic.getProduto().getId()).getPreco()
                        .multiply(BigDecimal.valueOf(ic.getQuantidade())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Pagamento pagamento = pagamentoService.criarEProcessarPagamento(
                req.tipoPagamento(), valorTotal, req.cartao());

        Pedido pedido = new Pedido(cliente, endereco.paraSnapshot(), carrinho.getItens(), pagamento);
        for (ItemPedido itemPedido : pedido.getItens()) {
            Produto produto = produtosTravados.get(itemPedido.getProduto().getId());
            produto.baixarEstoque(itemPedido.getQuantidade());
            produto.getVendedor().creditarSaldo(itemPedido.calcularSubtotal());
        }

        pedido.confirmar();
        pedido = pedidoRepository.saveAndFlush(pedido);
        pedido.gerarNotaFiscal();
        pedido = pedidoRepository.save(pedido);

        carrinho.limpar();
        carrinhoRepository.save(carrinho);

        return DtoMapper.toPedidoResponse(pedido);
    }

    @Transactional(readOnly = true)
    public List<PedidoDtos.PedidoResponse> listarMeusPedidos() {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        return pedidoRepository.findByClienteIdComDetalhes(cliente.getId())
                .stream()
                .map(DtoMapper::toPedidoResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PedidoDtos.PedidoResponse detalharPedido(Long pedidoId) {
        Pedido pedido = obterPedidoDoCliente(pedidoId);
        return DtoMapper.toPedidoResponse(pedido);
    }

    @Transactional
    public PedidoDtos.NotaFiscalResponse obterNotaFiscal(Long pedidoId) {
        Pedido pedido = obterPedidoDoCliente(pedidoId);
        NotaFiscal nf = pedido.gerarNotaFiscal();
        pedidoRepository.save(pedido);
        return DtoMapper.toNotaFiscalResponse(nf);
    }

    @Transactional
    public PedidoDtos.PedidoResponse cancelarPedido(Long pedidoId) {
        Pedido pedido = obterPedidoDoCliente(pedidoId);
        pedido.cancelar();
        Pedido salvo = pedidoRepository.save(pedido);
        return DtoMapper.toPedidoResponse(salvo);
    }

    private Pedido obterPedidoDoCliente(Long pedidoId) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Pedido pedido = sharedLookupService.obterPedido(pedidoId);
        if (!pedido.getCliente().getId().equals(cliente.getId())) {
            throw new RegraDeNegocioException("Você não tem permissão para acessar este pedido.", HttpStatus.FORBIDDEN);
        }
        return pedido;
    }
}
