package br.com.ahoy.controller;

import br.com.ahoy.domain.enums.StatusPedido;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.PedidoDtos;
import br.com.ahoy.service.ProdutoService;
import br.com.ahoy.service.VendedorService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Endpoints exclusivos do Vendedor (UC007, UC008, UC009, UC019, RN08).
 */
@RestController
@RequestMapping("/api/vendedor")
public class VendedorController {

    private final VendedorService vendedorService;
    private final ProdutoService produtoService;

    public VendedorController(VendedorService vendedorService, ProdutoService produtoService) {
        this.vendedorService = vendedorService;
        this.produtoService = produtoService;
    }

    @GetMapping("/dados-bancarios")
    public CatalogoDtos.DadosBancariosResponse obterDadosBancarios() {
        return vendedorService.obterDadosBancarios();
    }

    @PutMapping("/dados-bancarios")
    public CatalogoDtos.DadosBancariosResponse atualizarDadosBancarios(
            @Valid @RequestBody CatalogoDtos.DadosBancariosRequest req) {
        return vendedorService.validarEAtualizarDadosBancarios(req);
    }

    @GetMapping("/produtos")
    public List<CatalogoDtos.ProdutoResumoResponse> listarProdutos() {
        return produtoService.listarDoVendedor();
    }

    @PostMapping("/produtos")
    public ResponseEntity<CatalogoDtos.ProdutoResumoResponse> cadastrarProduto(
            @Valid @RequestBody CatalogoDtos.ProdutoRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(produtoService.cadastrar(req));
    }

    @PutMapping("/produtos/{id}")
    public CatalogoDtos.ProdutoResumoResponse atualizarProduto(
            @PathVariable Long id,
            @Valid @RequestBody CatalogoDtos.ProdutoRequest req) {
        return produtoService.atualizar(id, req);
    }

    @PatchMapping("/produtos/{id}/desativar")
    public CatalogoDtos.ProdutoResumoResponse desativarProduto(@PathVariable Long id) {
        return produtoService.desativar(id);
    }

    @PatchMapping("/produtos/{id}/reativar")
    public CatalogoDtos.ProdutoResumoResponse reativarProduto(@PathVariable Long id) {
        return produtoService.reativar(id);
    }

    @DeleteMapping("/produtos/{id}")
    public ResponseEntity<Void> excluirProduto(@PathVariable Long id) {
        produtoService.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/vendas")
    public CatalogoDtos.VendasResumoResponse listarVendas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) StatusPedido statusPedido,
            @RequestParam(required = false) Long produtoId
    ) {
        return vendedorService.listarVendas(dataInicio, dataFim, statusPedido, produtoId);
    }

    @PatchMapping("/pedidos/{id}/avancar")
    public PedidoDtos.PedidoResponse avancarStatusPedido(@PathVariable Long id) {
        return vendedorService.avancarStatusPedidoVendedor(id);
    }
}
