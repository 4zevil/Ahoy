package br.com.ahoy.service;

import br.com.ahoy.domain.model.*;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.*;
import br.com.ahoy.security.AhoyPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Helpers centralizados de busca, mapeamento e contexto autenticado para evitar duplicação (DRY) nos serviços.
 */
@Service
public class SharedLookupService {

    private final ClienteRepository clienteRepository;
    private final VendedorRepository vendedorRepository;
    private final AdministradorRepository administradorRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProdutoRepository produtoRepository;
    private final PedidoRepository pedidoRepository;
    private final AvaliacaoRepository avaliacaoRepository;

    public SharedLookupService(ClienteRepository clienteRepository,
                               VendedorRepository vendedorRepository,
                               AdministradorRepository administradorRepository,
                               UsuarioRepository usuarioRepository,
                               CategoriaRepository categoriaRepository,
                               ProdutoRepository produtoRepository,
                               PedidoRepository pedidoRepository,
                               AvaliacaoRepository avaliacaoRepository) {
        this.clienteRepository = clienteRepository;
        this.vendedorRepository = vendedorRepository;
        this.administradorRepository = administradorRepository;
        this.usuarioRepository = usuarioRepository;
        this.categoriaRepository = categoriaRepository;
        this.produtoRepository = produtoRepository;
        this.pedidoRepository = pedidoRepository;
        this.avaliacaoRepository = avaliacaoRepository;
    }

    public AhoyPrincipal obterPrincipal() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AhoyPrincipal principal)) {
            throw new RegraDeNegocioException("Sessão não autenticada.", HttpStatus.UNAUTHORIZED);
        }
        return principal;
    }

    public Usuario obterUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Usuário não encontrado.", HttpStatus.NOT_FOUND));
    }

    public Cliente obterClienteAutenticado() {
        Long id = obterPrincipal().usuarioId();
        return clienteRepository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Cliente não encontrado.", HttpStatus.FORBIDDEN));
    }

    public Vendedor obterVendedorAutenticado() {
        Long id = obterPrincipal().usuarioId();
        return vendedorRepository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Vendedor não encontrado.", HttpStatus.FORBIDDEN));
    }

    public Administrador obterAdminAutenticado() {
        Long id = obterPrincipal().usuarioId();
        return administradorRepository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Administrador não encontrado.", HttpStatus.FORBIDDEN));
    }

    public Vendedor obterVendedor(Long id) {
        return vendedorRepository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Vendedor não encontrado.", HttpStatus.NOT_FOUND));
    }

    public Categoria obterCategoria(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Categoria não encontrada.", HttpStatus.NOT_FOUND));
    }

    public Produto obterProduto(Long id) {
        return produtoRepository.findDetalheById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Produto não encontrado.", HttpStatus.NOT_FOUND));
    }

    public Pedido obterPedido(Long id) {
        return pedidoRepository.findByIdComDetalhes(id)
                .orElseThrow(() -> new RegraDeNegocioException("Pedido não encontrado.", HttpStatus.NOT_FOUND));
    }

    public void validarPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio != null && dataFim != null && dataInicio.isAfter(dataFim)) {
            throw new RegraDeNegocioException("A data inicial não pode ser posterior à data final.");
        }
    }

    public CatalogoDtos.ProdutoResumoResponse mapearProdutoResumo(Produto produto) {
        Double media = avaliacaoRepository.calcularMediaPorProduto(produto.getId());
        long total = avaliacaoRepository.countByProdutoId(produto.getId());
        double mediaArredondada = media == null
                ? 0.0
                : BigDecimal.valueOf(media).setScale(2, RoundingMode.HALF_UP).doubleValue();
        return DtoMapper.toProdutoResumo(produto, mediaArredondada, total);
    }

    public List<CatalogoDtos.ProdutoResumoResponse> mapearProdutosResumo(List<Produto> produtos) {
        return produtos.stream().map(this::mapearProdutoResumo).toList();
    }
}
