package br.com.ahoy.service;

import br.com.ahoy.domain.enums.StatusDenuncia;
import br.com.ahoy.domain.model.Cliente;
import br.com.ahoy.domain.model.Denuncia;
import br.com.ahoy.domain.model.Produto;
import br.com.ahoy.domain.model.Vendedor;
import br.com.ahoy.dto.DenunciaDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.DenunciaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Gerencia o registro idempotente e a consulta de denúncias do cliente (UC005, RN11, RF20).
 */
@Service
public class DenunciaService {

    private final SharedLookupService sharedLookupService;
    private final DenunciaRepository denunciaRepository;

    public DenunciaService(SharedLookupService sharedLookupService,
                           DenunciaRepository denunciaRepository) {
        this.sharedLookupService = sharedLookupService;
        this.denunciaRepository = denunciaRepository;
    }

    @Transactional
    public DenunciaDtos.DenunciaResponse registrarDenuncia(DenunciaDtos.CriarDenunciaRequest req) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();

        Produto produto = null;
        Vendedor vendedor = null;
        Optional<Denuncia> existente;

        switch (req.tipoAlvo()) {
            case PRODUTO -> {
                produto = sharedLookupService.obterProduto(req.alvoId());
                existente = denunciaRepository.findFirstByDenuncianteIdAndProdutoDenunciadoIdAndStatus(
                        cliente.getId(), produto.getId(), StatusDenuncia.EM_ANALISE);
            }
            case VENDEDOR -> {
                vendedor = sharedLookupService.obterVendedor(req.alvoId());
                existente = denunciaRepository.findFirstByDenuncianteIdAndVendedorDenunciadoIdAndStatus(
                        cliente.getId(), vendedor.getId(), StatusDenuncia.EM_ANALISE);
            }
            default -> throw new IllegalStateException("Tipo de alvo não suportado: " + req.tipoAlvo());
        }

        if (existente.isPresent()) {
            return DtoMapper.toDenunciaResponse(existente.get(), true);
        }

        Denuncia novaDenuncia = new Denuncia(cliente, req.motivo(), req.descricao(), produto, vendedor);
        Denuncia salva = denunciaRepository.save(novaDenuncia);
        return DtoMapper.toDenunciaResponse(salva, false);
    }

    @Transactional(readOnly = true)
    public List<DenunciaDtos.DenunciaResponse> listarMinhasDenuncias() {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        return denunciaRepository.findByDenuncianteIdOrderByDataHoraDesc(cliente.getId())
                .stream()
                .map(d -> DtoMapper.toDenunciaResponse(d, false))
                .toList();
    }
}
