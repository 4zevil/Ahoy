package br.com.ahoy.dto;

import br.com.ahoy.domain.enums.NivelAcesso;
import br.com.ahoy.domain.enums.StatusConta;
import br.com.ahoy.domain.enums.StatusProduto;
import br.com.ahoy.domain.model.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Mapeadores centralizados Entidade -> DTO para evitar duplicação (DRY) entre serviços.
 */
public final class DtoMapper {
    private DtoMapper() {}

    public static AuthDtos.EnderecoResponse toEnderecoResponse(Endereco e) {
        return new AuthDtos.EnderecoResponse(
                e.getId(), e.getLogradouro(), e.getNumero(), e.getComplemento(),
                e.getBairro(), e.getCidade(), e.getUf(), e.getCep(), e.formatar()
        );
    }

    public static AuthDtos.UsuarioResumoResponse toUsuarioResumo(Usuario u) {
        String nomeLoja = null;
        Boolean bancariosValidados = null;
        NivelAcesso nivel = null;
        BigDecimal saldo = null;
        if (u instanceof Cliente c) {
            saldo = c.getSaldo();
        } else if (u instanceof Vendedor v) {
            nomeLoja = v.getNomeLoja();
            bancariosValidados = v.isDadosBancariosValidados();
        } else if (u instanceof Administrador a) {
            nivel = a.getNivelAcesso();
        }
        return new AuthDtos.UsuarioResumoResponse(
                u.getId(), u.getNome(), u.getEmail(), u.getCpf(), u.getTelefone(),
                u.getTipoPerfil(), u.getStatus(), u.getMotivoSuspensao(),
                nomeLoja, bancariosValidados, nivel, saldo
        );
    }

    public static CatalogoDtos.CategoriaResponse toCategoriaResponse(Categoria c) {
        return new CatalogoDtos.CategoriaResponse(c.getId(), c.getNome(), c.getDescricao(), c.isAtiva());
    }

    public static CatalogoDtos.ProdutoResumoResponse toProdutoResumo(Produto p, double media, long totalAvaliacoes) {
        return new CatalogoDtos.ProdutoResumoResponse(
                p.getId(),
                p.getNome(),
                p.getDescricao(),
                p.getPreco(),
                p.getEstoque(),
                p.getFotoUrl(),
                p.getStatus(),
                p.getMotivoSuspensao(),
                p.getCategoria().getId(),
                p.getCategoria().getNome(),
                p.getVendedor().getId(),
                p.getVendedor().getNomeLoja(),
                media,
                totalAvaliacoes
        );
    }

    public static CatalogoDtos.AvaliacaoResponse toAvaliacaoResponse(Avaliacao a) {
        return new CatalogoDtos.AvaliacaoResponse(
                a.getId(), a.getNota(), a.getComentario(), a.getDataHora(),
                a.getCliente().getNome(), a.getProduto().getId()
        );
    }

    public static DenunciaDtos.DenunciaResponse toDenunciaResponse(Denuncia d, boolean jaExistiaEmAberto) {
        Long alvoId = d.getProdutoDenunciado() != null
                ? d.getProdutoDenunciado().getId()
                : d.getVendedorDenunciado().getId();
        String alvoNome = d.getProdutoDenunciado() != null
                ? d.getProdutoDenunciado().getNome()
                : d.getVendedorDenunciado().getNomeLoja();
        boolean alvoSuspenso = d.getProdutoDenunciado() != null
                ? d.getProdutoDenunciado().getStatus() == StatusProduto.SUSPENSO
                : d.getVendedorDenunciado().getStatus() == StatusConta.SUSPENSA;
        return new DenunciaDtos.DenunciaResponse(
                d.getId(), d.getProtocolo(), d.getMotivo(), d.getDescricao(), d.getDataHora(),
                d.getStatus(), d.getTipoAlvo(), alvoId, alvoNome,
                d.getDenunciante().getId(), d.getDenunciante().getNome(), jaExistiaEmAberto,
                d.isLida(), alvoSuspenso
        );
    }

    public static PedidoDtos.NotaFiscalResponse toNotaFiscalResponse(NotaFiscal nf) {
        if (nf == null) return null;
        return new PedidoDtos.NotaFiscalResponse(
                nf.getNumero(), nf.getDataEmissao(), nf.getValorTotal(),
                nf.getDadosComprador(), nf.getDadosVendedores(), nf.getFormaPagamento(), nf.exibir()
        );
    }

    public static PedidoDtos.PedidoResponse toPedidoResponse(Pedido p) {
        List<PedidoDtos.ItemPedidoResponse> itens = p.getItens().stream()
                .map(i -> new PedidoDtos.ItemPedidoResponse(
                        i.getProduto().getId(),
                        i.getNomeProduto(),
                        i.getQuantidade(),
                        i.getPrecoUnitario(),
                        i.calcularSubtotal(),
                        i.getProduto().getVendedor().getId(),
                        i.getProduto().getVendedor().getNomeLoja()
                ))
                .toList();
        return new PedidoDtos.PedidoResponse(
                p.getId(),
                p.getDataHora(),
                p.getStatus(),
                p.getEnderecoEntrega().formatar(),
                p.getValorTotal(),
                p.getPagamento().getTipoPagamento(),
                p.getPagamento().getStatus(),
                p.getPagamento().getDetalhesResumo(),
                itens,
                toNotaFiscalResponse(p.getNotaFiscal())
        );
    }
}
