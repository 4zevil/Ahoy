package br.com.ahoy.service;

import br.com.ahoy.domain.enums.StatusDenuncia;
import br.com.ahoy.domain.enums.TipoAlvoDenuncia;
import br.com.ahoy.domain.model.*;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.AuthDtos;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DenunciaDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.dto.PedidoDtos;
import br.com.ahoy.repository.*;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Serviço de operações administrativas (UC010, UC011, UC012, UC013, RN01, RN13, RN14, RN15).
 */
@Service
public class AdminService {

    private final SharedLookupService sharedLookupService;
    private final UsuarioRepository usuarioRepository;
    private final ProdutoRepository produtoRepository;
    private final PedidoRepository pedidoRepository;
    private final DenunciaRepository denunciaRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminService(SharedLookupService sharedLookupService,
                        UsuarioRepository usuarioRepository,
                        ProdutoRepository produtoRepository,
                        PedidoRepository pedidoRepository,
                        DenunciaRepository denunciaRepository,
                        PasswordEncoder passwordEncoder) {
        this.sharedLookupService = sharedLookupService;
        this.usuarioRepository = usuarioRepository;
        this.produtoRepository = produtoRepository;
        this.pedidoRepository = pedidoRepository;
        this.denunciaRepository = denunciaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AuthDtos.CadastroResponse cadastrarAdministrador(AuthDtos.CadastroAdminRequest req) {
        Administrador adminLogado = sharedLookupService.obterAdminAutenticado();
        adminLogado.exigirMaster();

        String emailNormalizado = req.email() == null ? "" : req.email().trim().toLowerCase();
        if (usuarioRepository.existsByEmailIgnoreCase(emailNormalizado)) {
            throw new RegraDeNegocioException(
                    "Já existe uma conta cadastrada com este e-mail (RN01).", HttpStatus.CONFLICT);
        }

        String senhaTemporariaHash = passwordEncoder.encode(UUID.randomUUID().toString());
        Administrador novoAdmin = adminLogado.criarNovoAdministrador(
                req.nome(), req.email(), senhaTemporariaHash, req.nivelAcesso());
        Administrador salvo = usuarioRepository.save(novoAdmin);

        String token = salvo.getTokenAtivacao();
        return new AuthDtos.CadastroResponse(
                salvo.getId(),
                salvo.getNome(),
                salvo.getEmail(),
                salvo.getTipoPerfil(),
                salvo.getStatus(),
                token,
                "/?ativarAdmin=" + token,
                "Administrador pré-cadastrado com sucesso! Utilize o link /?ativarAdmin=" + token
                        + " (POST /api/auth/ativar-admin) para definir a senha em até 24h."
        );
    }

    @Transactional(readOnly = true)
    public List<AuthDtos.UsuarioResumoResponse> listarUsuarios() {
        return usuarioRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(DtoMapper::toUsuarioResumo)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CatalogoDtos.ProdutoResumoResponse> listarProdutos() {
        return sharedLookupService.mapearProdutosResumo(
                produtoRepository.findAll(Sort.by(Sort.Direction.DESC, "id")));
    }

    @Transactional(readOnly = true)
    public List<PedidoDtos.PedidoResponse> listarPedidos() {
        return pedidoRepository.findAll(Sort.by(Sort.Direction.DESC, "dataHora")).stream()
                .map(DtoMapper::toPedidoResponse)
                .toList();
    }

    @Transactional
    public AuthDtos.UsuarioResumoResponse suspenderConta(Long usuarioId, String motivo) {
        Administrador adminLogado = sharedLookupService.obterAdminAutenticado();
        if (usuarioId.equals(adminLogado.getId())) {
            throw new RegraDeNegocioException("Você não pode suspender a própria conta (UC011).");
        }
        Usuario alvo = sharedLookupService.obterUsuario(usuarioId);
        if (alvo instanceof Administrador) {
            adminLogado.exigirMaster();
        }
        // SessaoToken.estaValido() verifica usuario.estaAtivo(), invalidando sessões ativas imediatamente.
        alvo.suspender(motivo);
        return DtoMapper.toUsuarioResumo(usuarioRepository.save(alvo));
    }

    @Transactional
    public AuthDtos.UsuarioResumoResponse reativarConta(Long usuarioId) {
        Administrador adminLogado = sharedLookupService.obterAdminAutenticado();
        Usuario alvo = sharedLookupService.obterUsuario(usuarioId);
        if (alvo instanceof Administrador) {
            adminLogado.exigirMaster();
        }
        alvo.reativar();
        return DtoMapper.toUsuarioResumo(usuarioRepository.save(alvo));
    }

    @Transactional
    public CatalogoDtos.ProdutoResumoResponse suspenderProduto(Long produtoId, String motivo) {
        Produto produto = sharedLookupService.obterProduto(produtoId);
        produto.suspender(motivo);
        return sharedLookupService.mapearProdutoResumo(produtoRepository.save(produto));
    }

    @Transactional
    public CatalogoDtos.ProdutoResumoResponse reativarProduto(Long produtoId) {
        Produto produto = sharedLookupService.obterProduto(produtoId);
        produto.reativarPeloAdmin();
        return sharedLookupService.mapearProdutoResumo(produtoRepository.save(produto));
    }

    @Transactional(readOnly = true)
    public List<DenunciaDtos.DenunciaResponse> listarDenuncias(StatusDenuncia status,
                                                              TipoAlvoDenuncia tipoAlvo,
                                                              LocalDate dataInicio,
                                                              LocalDate dataFim) {
        sharedLookupService.validarPeriodo(dataInicio, dataFim);
        LocalDateTime inicio = dataInicio != null ? dataInicio.atStartOfDay() : null;
        LocalDateTime fim = dataFim != null ? dataFim.atTime(LocalTime.MAX) : null;
        return denunciaRepository.buscarComFiltros(status, tipoAlvo, inicio, fim).stream()
                .map(d -> DtoMapper.toDenunciaResponse(d, false))
                .toList();
    }

    @Transactional
    public DenunciaDtos.DenunciaResponse atualizarStatusDenuncia(Long id, StatusDenuncia status) {
        Denuncia denuncia = denunciaRepository.findById(id)
                .orElseThrow(() -> new RegraDeNegocioException("Denúncia não encontrada.", HttpStatus.NOT_FOUND));
        denuncia.alterarStatus(status);
        return DtoMapper.toDenunciaResponse(denunciaRepository.save(denuncia), false);
    }

    @Transactional
    public PedidoDtos.PedidoResponse avancarStatusPedido(Long pedidoId) {
        Pedido pedido = sharedLookupService.obterPedido(pedidoId);
        pedido.avancarStatus();
        return DtoMapper.toPedidoResponse(pedidoRepository.save(pedido));
    }
}
