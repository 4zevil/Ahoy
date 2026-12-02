package br.com.ahoy.controller;

import br.com.ahoy.dto.AuthDtos;
import br.com.ahoy.dto.DenunciaDtos;
import br.com.ahoy.dto.PedidoDtos;
import br.com.ahoy.service.CarrinhoService;
import br.com.ahoy.service.ClienteEnderecoService;
import br.com.ahoy.service.DenunciaService;
import br.com.ahoy.service.PedidoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints exclusivos do Cliente (protegidos por ROLE_CLIENTE em SecurityConfig).
 */
@RestController
@RequestMapping("/api/cliente")
public class ClienteController {

    private final ClienteEnderecoService clienteEnderecoService;
    private final CarrinhoService carrinhoService;
    private final PedidoService pedidoService;
    private final DenunciaService denunciaService;

    public ClienteController(ClienteEnderecoService clienteEnderecoService,
                             CarrinhoService carrinhoService,
                             PedidoService pedidoService,
                             DenunciaService denunciaService) {
        this.clienteEnderecoService = clienteEnderecoService;
        this.carrinhoService = carrinhoService;
        this.pedidoService = pedidoService;
        this.denunciaService = denunciaService;
    }

    @GetMapping("/saldo")
    public ResponseEntity<AuthDtos.SaldoResponse> obterSaldo() {
        return ResponseEntity.ok(pedidoService.obterSaldoCliente());
    }

    @GetMapping("/enderecos")
    public ResponseEntity<List<AuthDtos.EnderecoResponse>> listarEnderecos() {
        return ResponseEntity.ok(clienteEnderecoService.listarEnderecos());
    }

    @PostMapping("/enderecos")
    public ResponseEntity<AuthDtos.EnderecoResponse> cadastrarEndereco(
            @Valid @RequestBody AuthDtos.EnderecoRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clienteEnderecoService.cadastrarEndereco(req));
    }

    @DeleteMapping("/enderecos/{id}")
    public ResponseEntity<Void> removerEndereco(@PathVariable Long id) {
        clienteEnderecoService.removerEndereco(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/carrinho")
    public ResponseEntity<PedidoDtos.CarrinhoResponse> obterCarrinho() {
        return ResponseEntity.ok(carrinhoService.obterCarrinho());
    }

    @PostMapping("/carrinho/itens")
    public ResponseEntity<PedidoDtos.CarrinhoResponse> adicionarItem(
            @Valid @RequestBody PedidoDtos.ItemCarrinhoRequest req) {
        return ResponseEntity.ok(carrinhoService.adicionarItem(req));
    }

    @PatchMapping("/carrinho/itens/{produtoId}")
    public ResponseEntity<PedidoDtos.CarrinhoResponse> alterarQuantidade(
            @PathVariable Long produtoId,
            @Valid @RequestBody PedidoDtos.AtualizarQuantidadeRequest req) {
        return ResponseEntity.ok(carrinhoService.alterarQuantidade(produtoId, req.quantidade()));
    }

    @DeleteMapping("/carrinho/itens/{produtoId}")
    public ResponseEntity<PedidoDtos.CarrinhoResponse> removerItem(@PathVariable Long produtoId) {
        return ResponseEntity.ok(carrinhoService.removerItem(produtoId));
    }

    @DeleteMapping("/carrinho")
    public ResponseEntity<PedidoDtos.CarrinhoResponse> limparCarrinho() {
        return ResponseEntity.ok(carrinhoService.limparCarrinho());
    }

    @PostMapping("/pedidos")
    public ResponseEntity<PedidoDtos.PedidoResponse> finalizarCompra(
            @Valid @RequestBody PedidoDtos.FinalizarCompraRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoService.finalizarCompra(req));
    }

    @GetMapping("/pedidos")
    public ResponseEntity<List<PedidoDtos.PedidoResponse>> listarMeusPedidos() {
        return ResponseEntity.ok(pedidoService.listarMeusPedidos());
    }

    @GetMapping("/pedidos/{id}")
    public ResponseEntity<PedidoDtos.PedidoResponse> detalharPedido(@PathVariable Long id) {
        return ResponseEntity.ok(pedidoService.detalharPedido(id));
    }

    @GetMapping("/pedidos/{id}/nota-fiscal")
    public ResponseEntity<PedidoDtos.NotaFiscalResponse> obterNotaFiscal(@PathVariable Long id) {
        return ResponseEntity.ok(pedidoService.obterNotaFiscal(id));
    }

    @PostMapping("/pedidos/{id}/cancelar")
    public ResponseEntity<PedidoDtos.PedidoResponse> cancelarPedido(@PathVariable Long id) {
        return ResponseEntity.ok(pedidoService.cancelarPedido(id));
    }

    @PostMapping("/denuncias")
    public ResponseEntity<DenunciaDtos.DenunciaResponse> registrarDenuncia(
            @Valid @RequestBody DenunciaDtos.CriarDenunciaRequest req) {
        DenunciaDtos.DenunciaResponse response = denunciaService.registrarDenuncia(req);
        HttpStatus status = response.jaExistiaEmAberto() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/denuncias")
    public ResponseEntity<List<DenunciaDtos.DenunciaResponse>> listarMinhasDenuncias() {
        return ResponseEntity.ok(denunciaService.listarMinhasDenuncias());
    }
}
