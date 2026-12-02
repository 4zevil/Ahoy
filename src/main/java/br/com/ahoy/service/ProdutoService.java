package br.com.ahoy.service;

import br.com.ahoy.domain.enums.StatusConta;
import br.com.ahoy.domain.enums.StatusProduto;
import br.com.ahoy.domain.model.Categoria;
import br.com.ahoy.domain.model.Produto;
import br.com.ahoy.domain.model.Vendedor;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.AvaliacaoRepository;
import br.com.ahoy.repository.CarrinhoRepository;
import br.com.ahoy.repository.ItemPedidoRepository;
import br.com.ahoy.repository.ProdutoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Serviços de catálogo público e gestão de produtos pelo vendedor (UC002, UC007, UC008, RN08-RN10, RN12).
 */
@Service
public class ProdutoService {

    private final ProdutoRepository produtoRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final ItemPedidoRepository itemPedidoRepository;
    private final CarrinhoRepository carrinhoRepository;
    private final SharedLookupService sharedLookupService;

    public ProdutoService(ProdutoRepository produtoRepository,
                          AvaliacaoRepository avaliacaoRepository,
                          ItemPedidoRepository itemPedidoRepository,
                          CarrinhoRepository carrinhoRepository,
                          SharedLookupService sharedLookupService) {
        this.produtoRepository = produtoRepository;
        this.avaliacaoRepository = avaliacaoRepository;
        this.itemPedidoRepository = itemPedidoRepository;
        this.carrinhoRepository = carrinhoRepository;
        this.sharedLookupService = sharedLookupService;
    }

    @Transactional(readOnly = true)
    public List<CatalogoDtos.ProdutoResumoResponse> buscarPublicos(String termo,
                                                                   Long categoriaId,
                                                                   BigDecimal precoMin,
                                                                   BigDecimal precoMax,
                                                                   boolean apenasEmEstoque) {
        if (precoMin != null && precoMax != null && precoMin.compareTo(precoMax) > 0) {
            throw new RegraDeNegocioException("O preço mínimo não pode ser maior que o preço máximo (UC002).");
        }
        String termoNormalizado = Validacao.vazio(termo) ? null : termo.trim();
        return sharedLookupService.mapearProdutosResumo(
                produtoRepository.buscarPublicos(
                        termoNormalizado,
                        categoriaId,
                        precoMin,
                        precoMax,
                        apenasEmEstoque,
                        StatusProduto.ATIVO,
                        StatusConta.ATIVA
                ));
    }

    @Transactional(readOnly = true)
    public CatalogoDtos.ProdutoDetalheResponse detalharPublico(Long id) {
        Produto produto = sharedLookupService.obterProduto(id);
        if (!produto.estaDisponivelParaCompra()) {
            throw new RegraDeNegocioException("Produto indisponível.", HttpStatus.NOT_FOUND);
        }

        List<CatalogoDtos.AvaliacaoResponse> avaliacoes = avaliacaoRepository.findByProdutoIdComCliente(id)
                .stream()
                .map(DtoMapper::toAvaliacaoResponse)
                .toList();

        List<CatalogoDtos.ProdutoResumoResponse> relacionados = sharedLookupService.mapearProdutosResumo(
                produtoRepository.buscarRelacionados(
                        produto.getCategoria().getId(),
                        id,
                        StatusProduto.ATIVO,
                        StatusConta.ATIVA
                ).stream().limit(4).toList());

        return new CatalogoDtos.ProdutoDetalheResponse(
                sharedLookupService.mapearProdutoResumo(produto),
                avaliacoes,
                relacionados
        );
    }

    @Transactional(readOnly = true)
    public List<CatalogoDtos.ProdutoResumoResponse> listarDoVendedor() {
        Vendedor vendedor = sharedLookupService.obterVendedorAutenticado();
        return sharedLookupService.mapearProdutosResumo(
                produtoRepository.findByVendedorIdOrderByIdDesc(vendedor.getId()));
    }

    @Transactional
    public CatalogoDtos.ProdutoResumoResponse cadastrar(CatalogoDtos.ProdutoRequest req) {
        Vendedor vendedor = sharedLookupService.obterVendedorAutenticado();
        vendedor.exigirDadosBancariosValidados();
        Categoria categoria = sharedLookupService.obterCategoria(req.categoriaId());
        Produto produto = new Produto(
                req.nome(),
                req.descricao(),
                req.preco(),
                req.estoque(),
                req.fotoUrl(),
                vendedor,
                categoria
        );
        return sharedLookupService.mapearProdutoResumo(produtoRepository.save(produto));
    }

    @Transactional
    public CatalogoDtos.ProdutoResumoResponse atualizar(Long id, CatalogoDtos.ProdutoRequest req) {
        Produto produto = obterProdutoDoVendedorAutenticado(id);
        Categoria categoria = sharedLookupService.obterCategoria(req.categoriaId());
        produto.atualizarInformacoes(
                req.nome(),
                req.descricao(),
                req.preco(),
                req.estoque(),
                req.fotoUrl(),
                categoria
        );
        return sharedLookupService.mapearProdutoResumo(produtoRepository.save(produto));
    }

    @Transactional
    public CatalogoDtos.ProdutoResumoResponse desativar(Long id) {
        Produto produto = obterProdutoDoVendedorAutenticado(id);
        produto.desativar();
        return sharedLookupService.mapearProdutoResumo(produtoRepository.save(produto));
    }

    @Transactional
    public CatalogoDtos.ProdutoResumoResponse reativar(Long id) {
        Produto produto = obterProdutoDoVendedorAutenticado(id);
        produto.reativarPeloVendedor();
        return sharedLookupService.mapearProdutoResumo(produtoRepository.save(produto));
    }

    @Transactional
    public void excluir(Long id) {
        Produto produto = obterProdutoDoVendedorAutenticado(id);
        if (itemPedidoRepository.existsByProdutoId(id)) {
            throw new RegraDeNegocioException(
                    "Este produto possui pedidos vinculados e não pode ser excluído; desative-o para preservar o histórico (UC008)."
            );
        }
        carrinhoRepository.removerProdutoDeTodosCarrinhos(id);
        produtoRepository.delete(produto);
    }

    private Produto obterProdutoDoVendedorAutenticado(Long produtoId) {
        Vendedor vendedor = sharedLookupService.obterVendedorAutenticado();
        Produto produto = sharedLookupService.obterProduto(produtoId);
        if (!produto.getVendedor().getId().equals(vendedor.getId())) {
            throw new RegraDeNegocioException(
                    "Você não tem permissão para gerenciar este produto (RN08).",
                    HttpStatus.FORBIDDEN
            );
        }
        return produto;
    }
}
