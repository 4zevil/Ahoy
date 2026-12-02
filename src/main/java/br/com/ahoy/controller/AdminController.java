package br.com.ahoy.controller;

import br.com.ahoy.domain.enums.StatusDenuncia;
import br.com.ahoy.domain.enums.TipoAlvoDenuncia;
import br.com.ahoy.dto.AuthDtos;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DenunciaDtos;
import br.com.ahoy.dto.PedidoDtos;
import br.com.ahoy.service.AdminService;
import br.com.ahoy.service.CategoriaService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Endpoints administrativos (protegidos por ROLE_ADMIN em SecurityConfig).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final CategoriaService categoriaService;

    public AdminController(AdminService adminService, CategoriaService categoriaService) {
        this.adminService = adminService;
        this.categoriaService = categoriaService;
    }

    @PostMapping("/administradores")
    public ResponseEntity<AuthDtos.CadastroResponse> cadastrarAdministrador(
            @Valid @RequestBody AuthDtos.CadastroAdminRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.cadastrarAdministrador(req));
    }

    @GetMapping("/usuarios")
    public ResponseEntity<List<AuthDtos.UsuarioResumoResponse>> listarUsuarios() {
        return ResponseEntity.ok(adminService.listarUsuarios());
    }

    @PostMapping("/usuarios/{id}/suspender")
    public ResponseEntity<AuthDtos.UsuarioResumoResponse> suspenderConta(
            @PathVariable Long id,
            @Valid @RequestBody DenunciaDtos.SuspensaoRequest req) {
        return ResponseEntity.ok(adminService.suspenderConta(id, req.motivo()));
    }

    @PostMapping("/usuarios/{id}/reativar")
    public ResponseEntity<AuthDtos.UsuarioResumoResponse> reativarConta(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.reativarConta(id));
    }

    @PatchMapping("/usuarios/{id}/saldo")
    public ResponseEntity<AuthDtos.UsuarioResumoResponse> atualizarSaldoCliente(
            @PathVariable Long id,
            @Valid @RequestBody AuthDtos.AtualizarSaldoRequest req) {
        return ResponseEntity.ok(adminService.atualizarSaldoCliente(id, req.saldo()));
    }

    @GetMapping("/produtos")
    public ResponseEntity<List<CatalogoDtos.ProdutoResumoResponse>> listarProdutos() {
        return ResponseEntity.ok(adminService.listarProdutos());
    }

    @PostMapping("/produtos/{id}/suspender")
    public ResponseEntity<CatalogoDtos.ProdutoResumoResponse> suspenderProduto(
            @PathVariable Long id,
            @Valid @RequestBody DenunciaDtos.SuspensaoRequest req) {
        return ResponseEntity.ok(adminService.suspenderProduto(id, req.motivo()));
    }

    @PostMapping("/produtos/{id}/reativar")
    public ResponseEntity<CatalogoDtos.ProdutoResumoResponse> reativarProduto(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.reativarProduto(id));
    }

    @GetMapping("/denuncias")
    public ResponseEntity<List<DenunciaDtos.DenunciaResponse>> listarDenuncias(
            @RequestParam(required = false) StatusDenuncia status,
            @RequestParam(required = false) TipoAlvoDenuncia tipoAlvo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim) {
        return ResponseEntity.ok(adminService.listarDenuncias(status, tipoAlvo, dataInicio, dataFim));
    }

    @PatchMapping("/denuncias/{id}/ler")
    public ResponseEntity<DenunciaDtos.DenunciaResponse> marcarDenunciaComoLida(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.marcarDenunciaComoLida(id));
    }

    @PostMapping("/denuncias/{id}/deixar-passar")
    public ResponseEntity<Void> deixarPassarDenuncia(@PathVariable Long id) {
        adminService.deixarPassarDenuncia(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/denuncias/{id}/suspender")
    public ResponseEntity<DenunciaDtos.DenunciaResponse> suspenderPorDenuncia(
            @PathVariable Long id,
            @Valid @RequestBody DenunciaDtos.SuspensaoRequest req) {
        return ResponseEntity.ok(adminService.suspenderPorDenuncia(id, req.motivo()));
    }

    @PostMapping("/denuncias/{id}/reverter")
    public ResponseEntity<DenunciaDtos.DenunciaResponse> reverterDecisaoDenuncia(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.reverterDecisaoDenuncia(id));
    }

    @PatchMapping("/denuncias/{id}/status")
    public ResponseEntity<DenunciaDtos.DenunciaResponse> atualizarStatusDenuncia(
            @PathVariable Long id,
            @Valid @RequestBody DenunciaDtos.AtualizarStatusDenunciaRequest req) {
        return ResponseEntity.ok(adminService.atualizarStatusDenuncia(id, req.status()));
    }

    @GetMapping("/categorias")
    public ResponseEntity<List<CatalogoDtos.CategoriaResponse>> listarCategorias() {
        return ResponseEntity.ok(categoriaService.listarTodas());
    }

    @PostMapping("/categorias")
    public ResponseEntity<CatalogoDtos.CategoriaResponse> criarCategoria(
            @Valid @RequestBody CatalogoDtos.CategoriaRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoriaService.criar(req));
    }

    @PutMapping("/categorias/{id}")
    public ResponseEntity<CatalogoDtos.CategoriaResponse> atualizarCategoria(
            @PathVariable Long id,
            @Valid @RequestBody CatalogoDtos.CategoriaRequest req) {
        return ResponseEntity.ok(categoriaService.atualizar(id, req));
    }

    @PatchMapping("/categorias/{id}/ativar")
    public ResponseEntity<CatalogoDtos.CategoriaResponse> ativarCategoria(@PathVariable Long id) {
        return ResponseEntity.ok(categoriaService.ativar(id));
    }

    @PatchMapping("/categorias/{id}/desativar")
    public ResponseEntity<CatalogoDtos.CategoriaResponse> desativarCategoria(@PathVariable Long id) {
        return ResponseEntity.ok(categoriaService.desativar(id));
    }

    @GetMapping("/pedidos")
    public ResponseEntity<List<PedidoDtos.PedidoResponse>> listarPedidos() {
        return ResponseEntity.ok(adminService.listarPedidos());
    }

    @PatchMapping("/pedidos/{id}/avancar")
    public ResponseEntity<PedidoDtos.PedidoResponse> avancarStatusPedido(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.avancarStatusPedido(id));
    }
}
