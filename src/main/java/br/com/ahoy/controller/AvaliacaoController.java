package br.com.ahoy.controller;

import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.service.AvaliacaoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints de avaliações de produtos (RF25).
 */
@RestController
public class AvaliacaoController {

    private final AvaliacaoService avaliacaoService;

    public AvaliacaoController(AvaliacaoService avaliacaoService) {
        this.avaliacaoService = avaliacaoService;
    }

    @GetMapping("/api/avaliacoes/produto/{produtoId}")
    public List<CatalogoDtos.AvaliacaoResponse> listarPorProduto(@PathVariable Long produtoId) {
        return avaliacaoService.listarPorProduto(produtoId);
    }

    @PostMapping("/api/cliente/avaliacoes")
    public ResponseEntity<CatalogoDtos.AvaliacaoResponse> avaliar(
            @Valid @RequestBody CatalogoDtos.AvaliacaoRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(avaliacaoService.avaliar(req));
    }
}
