package br.com.ahoy.config;

import br.com.ahoy.domain.enums.NivelAcesso;
import br.com.ahoy.domain.model.*;
import br.com.ahoy.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Carga inicial idempotente de dados de demonstração (Admin Master, categorias, vendedor/produtos e cliente).
 */
@Component
@ConditionalOnProperty(name = "ahoy.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private final AdministradorRepository administradorRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final VendedorRepository vendedorRepository;
    private final ProdutoRepository produtoRepository;
    private final ClienteRepository clienteRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(AdministradorRepository administradorRepository,
                           UsuarioRepository usuarioRepository,
                           CategoriaRepository categoriaRepository,
                           VendedorRepository vendedorRepository,
                           ProdutoRepository produtoRepository,
                           ClienteRepository clienteRepository,
                           PasswordEncoder passwordEncoder) {
        this.administradorRepository = administradorRepository;
        this.usuarioRepository = usuarioRepository;
        this.categoriaRepository = categoriaRepository;
        this.vendedorRepository = vendedorRepository;
        this.produtoRepository = produtoRepository;
        this.clienteRepository = clienteRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        seedAdminMaster();
        List<Categoria> categorias = seedCategorias();
        seedVendedorEProdutos(categorias);
        seedClienteDemo();
    }

    private void seedAdminMaster() {
        if (!administradorRepository.existsByNivelAcesso(NivelAcesso.MASTER)
                && !usuarioRepository.existsByEmailIgnoreCase("master@ahoy.com.br")) {
            Administrador master = new Administrador(
                    "Admin Master",
                    "master@ahoy.com.br",
                    passwordEncoder.encode("Master@123"),
                    NivelAcesso.MASTER
            );
            master.ativarDireto();
            administradorRepository.save(master);
        }
    }

    private List<Categoria> seedCategorias() {
        if (categoriaRepository.count() == 0) {
            List<Categoria> iniciais = List.of(
                    new Categoria("Eletrônicos", "Smartphones, áudio, TVs e acessórios eletrônicos."),
                    new Categoria("Informática", "Notebooks, periféricos, monitores e componentes."),
                    new Categoria("Casa e Decoração", "Móveis, iluminação e utilidades domésticas."),
                    new Categoria("Moda e Acessórios", "Roupas, calçados, relógios e bolsas."),
                    new Categoria("Livros e Papelaria", "Livros técnicos, literatura e material de escritório.")
            );
            return categoriaRepository.saveAll(iniciais);
        }
        return categoriaRepository.findAllByOrderByNomeAsc();
    }

    private void seedVendedorEProdutos(List<Categoria> categorias) {
        if (usuarioRepository.existsByEmailIgnoreCase("vendedor@ahoy.com.br")) {
            return;
        }
        Vendedor vendedor = new Vendedor(
                "Loja Ahoy Tech",
                "Loja Ahoy Tech",
                "vendedor@ahoy.com.br",
                passwordEncoder.encode("Vendedor@123"),
                "52998224725",
                "79999990001"
        );
        vendedor.atualizarDadosBancarios(new DadosBancarios("341", "1234", "123456", "52998224725"));
        vendedor.ativarDireto();
        Vendedor salvo = vendedorRepository.save(vendedor);

        if (produtoRepository.count() == 0 && !categorias.isEmpty()) {
            Categoria eletronicos = buscarCategoria(categorias, "Eletrônicos", 0);
            Categoria informatica = buscarCategoria(categorias, "Informática", 0);
            Categoria casa = buscarCategoria(categorias, "Casa e Decoração", 0);
            Categoria livros = buscarCategoria(categorias, "Livros e Papelaria", 0);

            List<Produto> produtos = List.of(
                    new Produto(
                            "Fone Bluetooth Ahoy ANC",
                            "Fone sem fio com cancelamento ativo de ruído e bateria de 30 horas.",
                            new BigDecimal("349.90"),
                            25,
                            "/img/fone.svg",
                            salvo,
                            eletronicos
                    ),
                    new Produto(
                            "Teclado Mecânico RGB Compacto",
                            "Teclado mecânico ABNT2 com switches táteis e iluminação personalizável.",
                            new BigDecimal("289.00"),
                            18,
                            "/img/teclado.svg",
                            salvo,
                            informatica
                    ),
                    new Produto(
                            "Luminária de Mesa Minimalista LED",
                            "Luminária articulada com ajuste de temperatura de cor e porta USB.",
                            new BigDecimal("159.50"),
                            30,
                            "/img/luminaria.svg",
                            salvo,
                            casa
                    ),
                    new Produto(
                            "Arquitetura Limpa e POO na Prática",
                            "Livro completo sobre design orientado a objetos, padrões e boas práticas.",
                            new BigDecimal("94.90"),
                            40,
                            "/img/livro.svg",
                            salvo,
                            livros
                    )
            );
            produtoRepository.saveAll(produtos);
        }
    }

    private void seedClienteDemo() {
        if (usuarioRepository.existsByEmailIgnoreCase("cliente@ahoy.com.br")) {
            return;
        }
        Cliente cliente = new Cliente(
                "Cliente Demo",
                "cliente@ahoy.com.br",
                passwordEncoder.encode("Cliente@123"),
                "11144477735",
                "79999990002"
        );
        cliente.cadastrarEndereco(new Endereco(
                "Av. Beira Mar",
                "1200",
                "Apto 402",
                "Treze de Julho",
                "Aracaju",
                "SE",
                "49020010"
        ));
        cliente.ativarDireto();
        clienteRepository.save(cliente);
    }

    private Categoria buscarCategoria(List<Categoria> categorias, String nome, int fallbackIndex) {
        return categorias.stream()
                .filter(c -> c.getNome().equalsIgnoreCase(nome))
                .findFirst()
                .orElse(categorias.get(Math.min(fallbackIndex, categorias.size() - 1)));
    }
}
