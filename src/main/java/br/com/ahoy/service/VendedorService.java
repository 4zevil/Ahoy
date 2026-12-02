package br.com.ahoy.service;

import br.com.ahoy.domain.enums.StatusPedido;
import br.com.ahoy.domain.model.DadosBancarios;
import br.com.ahoy.domain.model.ItemPedido;
import br.com.ahoy.domain.model.Pedido;
import br.com.ahoy.domain.model.Vendedor;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.CatalogoDtos;
import br.com.ahoy.dto.DtoMapper;
import br.com.ahoy.dto.PedidoDtos;
import br.com.ahoy.repository.ItemPedidoRepository;
import br.com.ahoy.repository.PedidoRepository;
import br.com.ahoy.repository.VendedorRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Serviços de conta bancária, vendas e expedição do vendedor (UC009, UC019, RN08, RF14, RF19, RF25).
 */
@Service
public class VendedorService {

    private final VendedorRepository vendedorRepository;
    private final ItemPedidoRepository itemPedidoRepository;
    private final PedidoRepository pedidoRepository;
    private final SharedLookupService sharedLookupService;

    public VendedorService(VendedorRepository vendedorRepository,
                           ItemPedidoRepository itemPedidoRepository,
                           PedidoRepository pedidoRepository,
                           SharedLookupService sharedLookupService) {
        this.vendedorRepository = vendedorRepository;
        this.itemPedidoRepository = itemPedidoRepository;
        this.pedidoRepository = pedidoRepository;
        this.sharedLookupService = sharedLookupService;
    }

    @Transactional(readOnly = true)
    public CatalogoDtos.DadosBancariosResponse obterDadosBancarios() {
        Vendedor vendedor = sharedLookupService.obterVendedorAutenticado();
        return toDadosBancariosResponse(vendedor);
    }

    @Transactional
    public CatalogoDtos.DadosBancariosResponse validarEAtualizarDadosBancarios(CatalogoDtos.DadosBancariosRequest req) {
        Vendedor vendedor = sharedLookupService.obterVendedorAutenticado();
        DadosBancarios novosDados = new DadosBancarios(
                req.banco(),
                req.agencia(),
                req.conta(),
                req.documentoTitular()
        );
        vendedor.atualizarDadosBancarios(novosDados);
        return toDadosBancariosResponse(vendedorRepository.save(vendedor));
    }

    @Transactional(readOnly = true)
    public CatalogoDtos.VendasResumoResponse listarVendas(LocalDate dataInicio,
                                                           LocalDate dataFim,
                                                           StatusPedido statusPedido,
                                                           Long produtoId) {
        sharedLookupService.validarPeriodo(dataInicio, dataFim);
        Vendedor vendedor = sharedLookupService.obterVendedorAutenticado();

        LocalDateTime inicio = dataInicio == null ? null : dataInicio.atStartOfDay();
        LocalDateTime fim = dataFim == null ? null : dataFim.atTime(LocalTime.MAX);

        List<ItemPedido> itens = itemPedidoRepository.buscarVendasDoVendedor(
                vendedor.getId(),
                statusPedido,
                produtoId,
                inicio,
                fim
        );

        List<CatalogoDtos.VendaItemResponse> vendas = itens.stream()
                .map(item -> new CatalogoDtos.VendaItemResponse(
                        item.getPedido().getId(),
                        item.getPedido().getDataHora(),
                        item.getPedido().getStatus(),
                        item.getProduto().getId(),
                        item.getNomeProduto(),
                        item.getQuantidade(),
                        item.getPrecoUnitario(),
                        item.calcularSubtotal(),
                        item.getPedido().getCliente().getNome()
                ))
                .toList();

        BigDecimal totalPeriodo = itens.stream()
                .filter(item -> item.getPedido().getStatus() != StatusPedido.CANCELADO)
                .map(ItemPedido::calcularSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        String alertaDadosBancarios = vendedor.isDadosBancariosValidados()
                ? null
                : "Seus dados bancários ainda não foram validados. Valide-os para cadastrar produtos e receber repasses (UC009 / UC019).";

        return new CatalogoDtos.VendasResumoResponse(
                vendedor.isDadosBancariosValidados(),
                alertaDadosBancarios,
                vendedor.getSaldoRecebido(),
                totalPeriodo,
                vendas
        );
    }

    @Transactional
    public PedidoDtos.PedidoResponse avancarStatusPedidoVendedor(Long pedidoId) {
        Vendedor vendedor = sharedLookupService.obterVendedorAutenticado();
        Pedido pedido = sharedLookupService.obterPedido(pedidoId);

        boolean pedidoExclusivoDoVendedor = !pedido.getItens().isEmpty()
                && pedido.getItens().stream()
                .allMatch(item -> item.getProduto().getVendedor().getId().equals(vendedor.getId()));
        if (!pedidoExclusivoDoVendedor) {
            throw new RegraDeNegocioException(
                    "Você só pode atualizar o status de pedidos exclusivamente seus (RN08).",
                    HttpStatus.FORBIDDEN
            );
        }

        pedido.avancarStatus();
        return DtoMapper.toPedidoResponse(pedidoRepository.save(pedido));
    }

    private CatalogoDtos.DadosBancariosResponse toDadosBancariosResponse(Vendedor vendedor) {
        DadosBancarios db = vendedor.getDadosBancarios();
        if (db == null) {
            return new CatalogoDtos.DadosBancariosResponse(
                    vendedor.isDadosBancariosValidados(),
                    null,
                    null,
                    null,
                    vendedor.getSaldoRecebido()
            );
        }
        return new CatalogoDtos.DadosBancariosResponse(
                vendedor.isDadosBancariosValidados(),
                db.getBanco(),
                db.getAgencia(),
                db.getContaMascarada(),
                vendedor.getSaldoRecebido()
        );
    }
}
