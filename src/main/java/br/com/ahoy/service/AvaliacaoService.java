package br.com.ahoy.service;

import br.com.ahoy.domain.model.Avaliacao;
import br.com.ahoy.domain.model.Cliente;
import br.com.ahoy.domain.model.Pedido;
import br.com.ahoy.domain.model.Produto;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.repository.AvaliacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Serviço de avaliações de produtos por clientes após entrega (RF25).
 */
@Service
public class AvaliacaoService {

    private final AvaliacaoRepository avaliacaoRepository;
    private final SharedLookupService sharedLookupService;

    public AvaliacaoService(AvaliacaoRepository avaliacaoRepository,
                            SharedLookupService sharedLookupService) {
        this.avaliacaoRepository = avaliacaoRepository;
        this.sharedLookupService = sharedLookupService;
    }

    @Transactional
    public CatalogoDtos.AvaliacaoResponse avaliar(CatalogoDtos.AvaliacaoRequest req) {
        Cliente cliente = sharedLookupService.obterClienteAutenticado();
        Pedido pedido = sharedLookupService.obterPedido(req.pedidoId());
        Produto produto = sharedLookupService.obterProduto(req.produtoId());

        if (avaliacaoRepository.existsByClienteIdAndProdutoIdAndPedidoId(
                cliente.getId(), produto.getId(), pedido.getId())) {
            throw new RegraDeNegocioException("Você já avaliou este produto para este pedido.");
        }

        Avaliacao avaliacao = new Avaliacao(cliente, produto, pedido, req.nota(), req.comentario());
        return DtoMapper.toAvaliacaoResponse(avaliacaoRepository.save(avaliacao));
    }

    @Transactional(readOnly = true)
    public List<CatalogoDtos.AvaliacaoResponse> listarPorProduto(Long produtoId) {
        sharedLookupService.obterProduto(produtoId);
        return avaliacaoRepository.findByProdutoIdComCliente(produtoId)
                .stream()
                .map(DtoMapper::toAvaliacaoResponse)
                .toList();
    }
}
