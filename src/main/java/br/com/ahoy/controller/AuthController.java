package br.com.ahoy.controller;

import br.com.ahoy.dto.AuthDtos;
import br.com.ahoy.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Endpoints públicos e autenticados de cadastro, ativação, login, logout e perfil.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/cadastro/cliente")
    public ResponseEntity<AuthDtos.CadastroResponse> cadastrarCliente(
            @Valid @RequestBody AuthDtos.CadastroClienteRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.cadastrarCliente(req));
    }

    @PostMapping("/cadastro/vendedor")
    public ResponseEntity<AuthDtos.CadastroResponse> cadastrarVendedor(
            @Valid @RequestBody AuthDtos.CadastroVendedorRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.cadastrarVendedor(req));
    }

    @GetMapping("/ativar")
    public ResponseEntity<Map<String, String>> ativarPorGet(@RequestParam("token") String token) {
        return ResponseEntity.ok(Map.of("mensagem", authService.ativarConta(token)));
    }

    @PostMapping("/ativar")
    public ResponseEntity<Map<String, String>> ativarPorPost(
            @RequestParam(value = "token", required = false) String tokenParam,
            @RequestBody(required = false) Map<String, String> body) {
        String token = tokenParam != null ? tokenParam : (body != null ? body.get("token") : null);
        return ResponseEntity.ok(Map.of("mensagem", authService.ativarConta(token)));
    }

    @PostMapping("/ativar-admin")
    public ResponseEntity<Map<String, String>> ativarAdministrador(
            @Valid @RequestBody AuthDtos.AtivarAdminRequest req) {
        return ResponseEntity.ok(Map.of("mensagem", authService.ativarAdministrador(req)));
    }

    @PostMapping("/reenviar-ativacao")
    public ResponseEntity<AuthDtos.CadastroResponse> reenviarAtivacao(
            @Valid @RequestBody AuthDtos.ReenviarAtivacaoRequest req) {
        return ResponseEntity.ok(authService.reenviarAtivacao(req.email()));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.LoginResponse> login(
            @Valid @RequestBody AuthDtos.LoginRequest req) {
        return ResponseEntity.ok(authService.login(req));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return ResponseEntity.ok(Map.of("mensagem", "Sessão encerrada com sucesso."));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthDtos.UsuarioResumoResponse> meuPerfil() {
        return ResponseEntity.ok(authService.meuPerfil());
    }

    @PostMapping("/alterar-senha")
    public ResponseEntity<Map<String, String>> alterarSenha(
            @Valid @RequestBody AuthDtos.AlterarSenhaRequest req) {
        authService.alterarSenha(req);
        return ResponseEntity.ok(Map.of("mensagem", "Senha alterada com sucesso."));
    }
}
