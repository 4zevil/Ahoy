package br.com.ahoy;

import br.com.ahoy.domain.enums.NivelAcesso;
import br.com.ahoy.domain.enums.StatusConta;
import br.com.ahoy.domain.enums.StatusPagamento;
import br.com.ahoy.domain.enums.StatusProduto;
import br.com.ahoy.domain.model.*;
import br.com.ahoy.domain.validation.RegraDeNegocioException;
import br.com.ahoy.domain.validation.Validacao;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ValidacaoEDominioTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void deveValidarCpfCnpjEmailELuhnCorretamente() {
        assertTrue(Validacao.cpfValido("52998224725"));
        assertFalse(Validacao.cpfValido("11111111111"));
        assertFalse(Validacao.cpfValido("12345678900"));
        assertTrue(Validacao.cnpjValido("11222333000181"));
        assertFalse(Validacao.cnpjValido("11222333000182"));
        assertTrue(Validacao.emailValido("usuario.teste@ahoy.com.br"));
        assertFalse(Validacao.emailValido("email-invalido"));
        assertTrue(Validacao.luhn("4111111111111111"));
        assertFalse(Validacao.luhn("4111111111111112"));
        assertEquals("Visa", Validacao.detectarBandeira("4111111111111111"));
        assertEquals("Mastercard", Validacao.detectarBandeira("5500000000000004"));
    }

    @Test
    void deveProtegerEncapsulamentoBancarioERegrasDeProduto() {
        Vendedor vendedor = new Vendedor(
                "Maria", "Loja Maria", "maria@ahoy.com.br",
                encoder.encode("Senha@123"), "52998224725", "79999990000"
        );
        Categoria cat = new Categoria("Eletrônicos", "Desc");

        // UC019: sem dados bancários validados não cadastra produto
        assertThrows(RegraDeNegocioException.class, () ->
                new Produto("Mouse", "Mouse sem fio", new BigDecimal("99.90"), 5, "/img/p.png", vendedor, cat));

        // Titular diferente do vendedor deve ser recusado
        assertThrows(RegraDeNegocioException.class, () ->
                vendedor.atualizarDadosBancarios(new DadosBancarios("341", "1234", "123456", "11144477735")));

        vendedor.atualizarDadosBancarios(new DadosBancarios("341", "1234", "123456", "52998224725"));
        assertEquals("****56", vendedor.getDadosBancarios().getContaMascarada());

        // RN09: preço <= 0 ou estoque < 0 proibidos
        assertThrows(RegraDeNegocioException.class, () ->
                new Produto("Mouse", "Mouse sem fio", BigDecimal.ZERO, 5, "/img/p.png", vendedor, cat));
        assertThrows(RegraDeNegocioException.class, () ->
                new Produto("Mouse", "Mouse sem fio", new BigDecimal("50.00"), -1, "/img/p.png", vendedor, cat));

        vendedor.ativarDireto();
        Produto p = new Produto("Mouse", "Mouse sem fio", new BigDecimal("100.00"), 3, "/img/p.png", vendedor, cat);

        // RN03 / RN06: não baixa acima do estoque
        assertThrows(RegraDeNegocioException.class, () -> p.baixarEstoque(4));
        p.baixarEstoque(2);
        assertEquals(1, p.getEstoque());

        // UC008 3a: produto suspenso não pode ser reativado pelo vendedor
        assertThrows(RegraDeNegocioException.class, () -> p.suspender("")); // RN15
        p.suspender("Anúncio irregular");
        assertEquals(StatusProduto.SUSPENSO, p.getStatus());
        assertThrows(RegraDeNegocioException.class, p::reativarPeloVendedor);
    }

    @Test
    void deveMascararCartaoENaoArmazenarCvvECongelarPrecoNoPedido() {
        PagamentoCartao pg = new PagamentoCartao(
                new BigDecimal("200.00"), "4111111111111111", "JOAO SILVA", "12/29", "123"
        );
        assertEquals("**** **** **** 1111", pg.getNumeroMascarado());
        assertEquals("Visa", pg.getBandeira());
        assertTrue(pg.processar());
        assertEquals(StatusPagamento.APROVADO, pg.getStatus());

        // Cartão vencido / Luhn inválido / CVV inválido
        assertThrows(RegraDeNegocioException.class, () ->
                new PagamentoCartao(BigDecimal.TEN, "4111111111111112", "JOAO", "12/29", "123"));
        assertThrows(RegraDeNegocioException.class, () ->
                new PagamentoCartao(BigDecimal.TEN, "4111111111111111", "JOAO", "01/20", "123"));
        assertThrows(RegraDeNegocioException.class, () ->
                new PagamentoCartao(BigDecimal.TEN, "4111111111111111", "JOAO", "12/29", "12"));

        // Carrinho imutável + RN05 preço congelado no Pedido
        Cliente cli = new Cliente("João", "joao@ahoy.com.br", encoder.encode("Senha@123"), "11144477735", "79999990001");
        cli.ativarDireto();
        Vendedor vend = new Vendedor("Ana", "Ana Store", "ana@ahoy.com.br", encoder.encode("Senha@123"), "52998224725", "79999990002");
        vend.atualizarDadosBancarios(new DadosBancarios("001", "1111", "22222", "52998224725"));
        vend.ativarDireto();
        Categoria cat = new Categoria("Livros", "Livros");
        Produto prod = new Produto("Livro Java", "POO completa", new BigDecimal("80.00"), 10, "/img/l.svg", vend, cat);

        Carrinho carrinho = cli.obterOuCriarCarrinho();
        carrinho.adicionarItem(prod, 2);
        assertThrows(UnsupportedOperationException.class, () -> carrinho.getItens().clear());

        EnderecoEntrega snap = new Endereco("Rua A", "10", "", "Centro", "Aracaju", "SE", "49000000").paraSnapshot();
        Pedido pedido = new Pedido(cli, snap, carrinho.getItens(), pg);
        prod.alterarPreco(new BigDecimal("150.00"));
        assertEquals(new BigDecimal("80.00"), pedido.getItens().get(0).getPrecoUnitario());
        assertEquals(new BigDecimal("160.00"), pedido.getValorTotal());
    }

    @Test
    void deveRestringirCadastroAdminApenasParaMasterERegistrarSuspensao() {
        Administrador comum = new Administrador("Comum", "comum@ahoy.com.br", encoder.encode("Senha@123"), NivelAcesso.COMUM);
        comum.ativarDireto();
        assertThrows(RegraDeNegocioException.class, () ->
                comum.criarNovoAdministrador("Novo", "novo@ahoy.com.br", encoder.encode("Tmp@123"), NivelAcesso.COMUM));

        Administrador master = new Administrador("Master", "master2@ahoy.com.br", encoder.encode("Senha@123"), NivelAcesso.MASTER);
        master.ativarDireto();
        Administrador criado = master.criarNovoAdministrador("Novo", "novo@ahoy.com.br", encoder.encode("Tmp@123"), NivelAcesso.COMUM);
        assertEquals(StatusConta.PENDENTE, criado.getStatus());
        assertNotNull(criado.getTokenAtivacao());
    }

    @Test
    void deveControlarSaldoLimitadoDoClienteEDevolverNoCancelamento() {
        Cliente cli = new Cliente("Carlos", "carlos@ahoy.com.br", encoder.encode("Senha@123"), "11144477735", "79999990001");
        assertEquals(new BigDecimal("1000.00"), cli.getSaldo());

        assertThrows(RegraDeNegocioException.class, () -> cli.definirSaldo(new BigDecimal("-1.00")));
        cli.definirSaldo(new BigDecimal("250.00"));
        assertTrue(cli.temSaldoSuficiente(new BigDecimal("250.00")));
        assertFalse(cli.temSaldoSuficiente(new BigDecimal("250.01")));
        assertThrows(RegraDeNegocioException.class, () -> cli.debitarSaldo(new BigDecimal("250.01")));

        cli.debitarSaldo(new BigDecimal("160.00"));
        assertEquals(new BigDecimal("90.00"), cli.getSaldo());

        Vendedor vend = new Vendedor("Ana", "Ana Store", "ana2@ahoy.com.br", encoder.encode("Senha@123"), "52998224725", "79999990002");
        vend.atualizarDadosBancarios(new DadosBancarios("001", "1111", "22222", "52998224725"));
        vend.ativarDireto();
        Categoria cat = new Categoria("Livros", "Livros");
        Produto prod = new Produto("Livro Java", "POO completa", new BigDecimal("80.00"), 10, "/img/l.svg", vend, cat);

        Carrinho carrinho = cli.obterOuCriarCarrinho();
        carrinho.adicionarItem(prod, 2);
        PagamentoPix pg = new PagamentoPix(new BigDecimal("160.00"));
        pg.processar();
        EnderecoEntrega snap = new Endereco("Rua A", "10", "", "Centro", "Aracaju", "SE", "49000000").paraSnapshot();
        Pedido pedido = new Pedido(cli, snap, carrinho.getItens(), pg);
        pedido.confirmar();

        pedido.cancelar();
        assertEquals(new BigDecimal("250.00"), cli.getSaldo());
    }
}
