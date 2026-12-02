package br.com.ahoy.service;

import br.com.ahoy.domain.enums.TipoPagamento;
import br.com.ahoy.domain.model.Pagamento;
import br.com.ahoy.domain.model.PagamentoBoleto;
import br.com.ahoy.domain.model.PagamentoCartao;
import br.com.ahoy.domain.model.PagamentoPix;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.dto.PedidoDtos;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Orquestra a criação e o processamento polimórfico de pagamentos (UC017, RF24, RNF03).
 */
@Service
public class PagamentoService {

    @Transactional
    public Pagamento criarEProcessarPagamento(TipoPagamento tipo,
                                              BigDecimal valor,
                                              PedidoDtos.DadosCartaoRequest dadosCartao) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Forma de pagamento é obrigatória.");
        }

        Pagamento pagamento = switch (tipo) {
            case CARTAO -> criarPagamentoCartao(valor, dadosCartao);
            case PIX -> new PagamentoPix(valor);
            case BOLETO -> new PagamentoBoleto(valor);
        };

        if (!pagamento.processar()) {
            throw new RegraDeNegocioException("Transação recusada pela operadora.", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        return pagamento;
    }

    private PagamentoCartao criarPagamentoCartao(BigDecimal valor, PedidoDtos.DadosCartaoRequest dadosCartao) {
        if (dadosCartao == null) {
            throw new RegraDeNegocioException("Dados do cartão são obrigatórios para pagamento com cartão.");
        }
        return new PagamentoCartao(
                valor,
                dadosCartao.numero(),
                dadosCartao.titular(),
                dadosCartao.validade(),
                dadosCartao.cvv()
        );
    }
}
