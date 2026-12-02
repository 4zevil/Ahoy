package br.com.ahoy.controller;

import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.CategoriaRepository;
import br.com.ahoy.service.ProdutoService;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Endpoints públicos de consulta de produtos e categorias (UC002 / RN10).
 */
@RestController
@RequestMapping("/api")
public class ProdutoController {

    private final ProdutoService produtoService;
    private final CategoriaRepository categoriaRepository;

    public ProdutoController(ProdutoService produtoService, CategoriaRepository categoriaRepository) {
        this.produtoService = produtoService;
        this.categoriaRepository = categoriaRepository;
    }

    @GetMapping("/produtos")
    public List<CatalogoDtos.ProdutoResumoResponse> buscarPublicos(
            @RequestParam(required = false) String termo,
            @RequestParam(required = false) Long categoriaId,
            @RequestParam(required = false) BigDecimal precoMin,
            @RequestParam(required = false) BigDecimal precoMax,
            @RequestParam(defaultValue = "false") boolean apenasEmEstoque
    ) {
        return produtoService.buscarPublicos(termo, categoriaId, precoMin, precoMax, apenasEmEstoque);
    }

    @GetMapping("/produtos/{id}")
    public CatalogoDtos.ProdutoDetalheResponse detalharPublico(@PathVariable Long id) {
        return produtoService.detalharPublico(id);
    }

    @GetMapping("/categorias")
    public List<CatalogoDtos.CategoriaResponse> listarCategoriasAtivas() {
        return categoriaRepository.findByAtivaTrueOrderByNomeAsc()
                .stream()
                .map(DtoMapper::toCategoriaResponse)
                .toList();
    }
}
