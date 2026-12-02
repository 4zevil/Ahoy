package br.com.ahoy.service;

import br.com.ahoy.domain.enums.StatusConta;
import br.com.ahoy.domain.model.*;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import br.com.ahoy.dto.AuthDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.ClienteRepository;
import br.com.ahoy.repository.SessaoTokenRepository;
import br.com.ahoy.repository.UsuarioRepository;
import br.com.ahoy.repository.VendedorRepository;
import br.com.ahoy.security.AhoyPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Serviço de autenticação, cadastro, ativação e gestão de sessão (UC001, UC006, UC010, UC014-UC016, RF01-RF05, RF10).
 */
@Service
public class AuthService {

    private static final int HORAS_VALIDADE_ATIVACAO = 24;

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final VendedorRepository vendedorRepository;
    private final SessaoTokenRepository sessaoTokenRepository;
    private final SharedLookupService sharedLookupService;
    private final PasswordEncoder passwordEncoder;
    private final int expirationHours;

    public AuthService(UsuarioRepository usuarioRepository,
                       ClienteRepository clienteRepository,
                       VendedorRepository vendedorRepository,
                       SessaoTokenRepository sessaoTokenRepository,
                       SharedLookupService sharedLookupService,
                       PasswordEncoder passwordEncoder,
                       @Value("${ahoy.token.expiration-hours:24}") int expirationHours) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.vendedorRepository = vendedorRepository;
        this.sessaoTokenRepository = sessaoTokenRepository;
        this.sharedLookupService = sharedLookupService;
        this.passwordEncoder = passwordEncoder;
        this.expirationHours = expirationHours;
    }

    @Transactional
    public AuthDtos.CadastroResponse cadastrarCliente(AuthDtos.CadastroClienteRequest req) {
        validarNovoCadastroUsuario(req.email(), req.cpf(), req.senha(), req.confirmacaoSenha());
        Endereco endereco = construirEnderecoObrigatorio(req.endereco());

        Cliente cliente = new Cliente(
                req.nome(),
                req.email(),
                passwordEncoder.encode(req.senha()),
                req.cpf(),
                req.telefone()
        );
        cliente.cadastrarEndereco(endereco);
        String token = cliente.gerarTokenAtivacao(HORAS_VALIDADE_ATIVACAO);
        Cliente salvo = clienteRepository.save(cliente);

        return toCadastroResponse(
                salvo,
                "/api/auth/ativar?token=" + token,
                "Cadastro realizado com sucesso! Confirme seu e-mail através do link de ativação."
        );
    }

    @Transactional
    public AuthDtos.CadastroResponse cadastrarVendedor(AuthDtos.CadastroVendedorRequest req) {
        validarNovoCadastroUsuario(req.email(), req.cpf(), req.senha(), req.confirmacaoSenha());
        construirEnderecoObrigatorio(req.endereco());

        Vendedor vendedor = new Vendedor(
                req.nome(),
                req.nomeLoja(),
                req.email(),
                passwordEncoder.encode(req.senha()),
                req.cpf(),
                req.telefone()
        );
        String token = vendedor.gerarTokenAtivacao(HORAS_VALIDADE_ATIVACAO);
        Vendedor salvo = vendedorRepository.save(vendedor);

        return toCadastroResponse(
                salvo,
                "/api/auth/ativar?token=" + token,
                "Cadastro de vendedor realizado com sucesso! Confirme seu e-mail através do link de ativação."
        );
    }

    @Transactional
    public String ativarConta(String token) {
        if (Validacao.vazio(token)) {
            throw new RegraDeNegocioException("Token de ativação é obrigatório.");
        }
        Usuario usuario = usuarioRepository.findByTokenAtivacao(token.trim())
                .orElseThrow(() -> new RegraDeNegocioException("Token de ativação inválido."));

        boolean jaAtiva = usuario.getStatus() == StatusConta.ATIVA;
        usuario.ativarComToken(token.trim(), null);
        usuarioRepository.save(usuario);

        return jaAtiva
                ? "Esta conta já estava ativa. Você já pode fazer login."
                : "Conta ativada com sucesso! Agora você já pode acessar a plataforma.";
    }

    @Transactional
    public String ativarAdministrador(AuthDtos.AtivarAdminRequest req) {
        if (Validacao.vazio(req.token())) {
            throw new RegraDeNegocioException("Token de ativação é obrigatório.");
        }
        Usuario usuario = usuarioRepository.findByTokenAtivacao(req.token().trim())
                .orElseThrow(() -> new RegraDeNegocioException("Token de ativação inválido."));

        if (!(usuario instanceof Administrador)) {
            throw new RegraDeNegocioException("Token inválido para ativação de administrador.");
        }
        validarSenhaEConfirmacao(req.senha(), req.confirmacaoSenha());

        usuario.ativarComToken(req.token().trim(), passwordEncoder.encode(req.senha()));
        usuarioRepository.save(usuario);

        return "Conta de administrador ativada com sucesso! Você já pode fazer login.";
    }

    @Transactional
    public AuthDtos.CadastroResponse reenviarAtivacao(String email) {
        if (Validacao.vazio(email)) {
            throw new RegraDeNegocioException("E-mail é obrigatório.");
        }
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new RegraDeNegocioException(
                        "Nenhuma conta encontrada para o e-mail informado.", HttpStatus.NOT_FOUND));

        if (usuario.getStatus() == StatusConta.ATIVA) {
            throw new RegraDeNegocioException("Esta conta já está ativa. Faça login normalmente.");
        }
        if (usuario.getStatus() == StatusConta.SUSPENSA) {
            throw new RegraDeNegocioException(
                    "Conta suspensa: " + usuario.getMotivoSuspensao(), HttpStatus.FORBIDDEN);
        }

        String novoToken = usuario.gerarTokenAtivacao(HORAS_VALIDADE_ATIVACAO);
        Usuario salvo = usuarioRepository.save(usuario);
        String link = salvo instanceof Administrador
                ? "/?ativarAdmin=" + novoToken
                : "/api/auth/ativar?token=" + novoToken;

        return toCadastroResponse(
                salvo,
                link,
                "Novo link de ativação gerado com validade de 24 horas."
        );
    }

    @Transactional
    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest req) {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new RegraDeNegocioException(
                        "E-mail ou senha incorretos.", HttpStatus.UNAUTHORIZED));

        if (!usuario.conferirSenha(req.senha(), passwordEncoder)) {
            throw new RegraDeNegocioException("E-mail ou senha incorretos.", HttpStatus.UNAUTHORIZED);
        }

        if (!Validacao.vazio(req.perfilEsperado())
                && !usuario.getTipoPerfil().equalsIgnoreCase(req.perfilEsperado().trim())) {
            throw new RegraDeNegocioException("E-mail ou senha incorretos.", HttpStatus.UNAUTHORIZED);
        }

        if (usuario.getStatus() == StatusConta.PENDENTE) {
            throw new RegraDeNegocioException(
                    "Conta pendente de confirmação de e-mail. Verifique seu link de ativação.",
                    HttpStatus.FORBIDDEN);
        }

        if (usuario.getStatus() == StatusConta.SUSPENSA) {
            throw new RegraDeNegocioException(
                    "Conta suspensa: " + usuario.getMotivoSuspensao(),
                    HttpStatus.FORBIDDEN);
        }

        SessaoToken sessao = new SessaoToken(usuario, expirationHours);
        sessaoTokenRepository.save(sessao);

        String nomeLoja = null;
        Boolean dadosBancariosValidados = null;
        BigDecimal saldo = null;
        if (usuario instanceof Cliente c) {
            saldo = c.getSaldo();
        } else if (usuario instanceof Vendedor v) {
            nomeLoja = v.getNomeLoja();
            dadosBancariosValidados = v.isDadosBancariosValidados();
        }
        var nivelAcesso = usuario instanceof Administrador a ? a.getNivelAcesso() : null;

        return new AuthDtos.LoginResponse(
                sessao.getToken(),
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getTipoPerfil(),
                nivelAcesso,
                dadosBancariosValidados,
                nomeLoja,
                saldo
        );
    }

    @Transactional
    public void logout(String bearerHeader) {
        String token = extrairToken(bearerHeader);
        if (Validacao.vazio(token)) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof AhoyPrincipal principal) {
                token = principal.token();
            }
        }
        if (Validacao.vazio(token)) {
            return;
        }
        sessaoTokenRepository.findById(token).ifPresent(sessao -> {
            sessao.revogar();
            sessaoTokenRepository.save(sessao);
        });
    }

    @Transactional
    public void alterarSenha(AuthDtos.AlterarSenhaRequest req) {
        if (!Objects.equals(req.novaSenha(), req.confirmacaoNovaSenha())) {
            throw new RegraDeNegocioException("A confirmação da nova senha não confere.");
        }
        Long usuarioId = sharedLookupService.obterPrincipal().usuarioId();
        Usuario usuario = sharedLookupService.obterUsuario(usuarioId);
        usuario.alterarSenha(req.senhaAtual(), req.novaSenha(), passwordEncoder);
        usuarioRepository.save(usuario);
    }

    @Transactional(readOnly = true)
    public AuthDtos.UsuarioResumoResponse meuPerfil() {
        Long usuarioId = sharedLookupService.obterPrincipal().usuarioId();
        Usuario usuario = sharedLookupService.obterUsuario(usuarioId);
        return DtoMapper.toUsuarioResumo(usuario);
    }

    private void validarNovoCadastroUsuario(String email, String cpf, String senha, String confirmacaoSenha) {
        validarSenhaEConfirmacao(senha, confirmacaoSenha);

        String emailNormalizado = email == null ? "" : email.trim().toLowerCase();
        if (usuarioRepository.existsByEmailIgnoreCase(emailNormalizado)) {
            throw new RegraDeNegocioException(
                    "Já existe uma conta cadastrada com este e-mail (RN01).", HttpStatus.CONFLICT);
        }

        String cpfDigitos = Validacao.soDigitos(cpf);
        if (!Validacao.vazio(cpfDigitos) && usuarioRepository.existsByCpf(cpfDigitos)) {
            throw new RegraDeNegocioException(
                    "Já existe uma conta cadastrada com este CPF.", HttpStatus.CONFLICT);
        }
    }

    private void validarSenhaEConfirmacao(String senha, String confirmacaoSenha) {
        if (!Objects.equals(senha, confirmacaoSenha)) {
            throw new RegraDeNegocioException("A senha e a confirmação de senha não coincidem.");
        }
        if (!Validacao.senhaForte(senha)) {
            throw new RegraDeNegocioException("A senha deve ter pelo menos 6 caracteres, com letra e número.");
        }
    }

    private Endereco construirEnderecoObrigatorio(AuthDtos.EnderecoRequest req) {
        if (req == null) {
            throw new RegraDeNegocioException("Endereço é obrigatório.");
        }
        return new Endereco(
                req.logradouro(),
                req.numero(),
                req.complemento(),
                req.bairro(),
                req.cidade(),
                req.uf(),
                req.cep()
        );
    }

    private AuthDtos.CadastroResponse toCadastroResponse(Usuario u, String linkAtivacao, String mensagem) {
        return new AuthDtos.CadastroResponse(
                u.getId(),
                u.getNome(),
                u.getEmail(),
                u.getTipoPerfil(),
                u.getStatus(),
                u.getTokenAtivacao(),
                linkAtivacao,
                mensagem
        );
    }

    private String extrairToken(String bearerHeader) {
        if (bearerHeader != null && bearerHeader.startsWith("Bearer ")) {
            return bearerHeader.substring(7).trim();
        }
        return null;
    }
}
