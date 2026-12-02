package br.com.ahoy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CatalogoCheckoutDenunciaAvaliacaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String login(String email, String senha) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","senha":"%s"}
                                """.formatted(email, senha)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void deveExecutarCicloCompletoCompraNotaCancelamentoAvaliacaoEDenuncia() throws Exception {
        String tokenCliente = login("cliente@ahoy.com.br", "Cliente@123");
        String tokenVendedor = login("vendedor@ahoy.com.br", "Vendedor@123");
        String tokenAdmin = login("master@ahoy.com.br", "Master@123");

        // 1. Vendedor faz upload de foto (UC007) e cadastra produto
        MockMultipartFile img = new MockMultipartFile("arquivo", "produto.png", "image/png", new byte[]{1, 2, 3, 4});
        MvcResult upRes = mockMvc.perform(multipart("/api/uploads/imagem")
                        .file(img)
                        .header("Authorization", "Bearer " + tokenVendedor))
                .andExpect(status().isOk())
                .andReturn();
        String fotoUrl = objectMapper.readTree(upRes.getResponse().getContentAsString()).get("url").asText();
        assertTrue(fotoUrl.startsWith("/uploads/"));

        MvcResult catsRes = mockMvc.perform(get("/api/categorias")).andExpect(status().isOk()).andReturn();
        Long categoriaId = objectMapper.readTree(catsRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        MvcResult prodRes = mockMvc.perform(post("/api/vendedor/produtos")
                        .header("Authorization", "Bearer " + tokenVendedor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Webcam Full HD Ahoy",
                                  "descricao": "Webcam 1080p com microfone embutido",
                                  "preco": 250.00,
                                  "estoque": 5,
                                  "fotoUrl": "%s",
                                  "categoriaId": %d
                                }
                                """.formatted(fotoUrl, categoriaId)))
                .andExpect(status().isCreated())
                .andReturn();
        Long produtoId = objectMapper.readTree(prodRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. Busca pública (UC002): encontra produto e bloqueia preçoMin > preçoMax
        mockMvc.perform(get("/api/produtos").param("termo", "Webcam"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(produtoId));

        mockMvc.perform(get("/api/produtos").param("precoMin", "500").param("precoMax", "100"))
                .andExpect(status().isBadRequest());

        // 3. Carrinho (UC004 / RN03): recusa quantidade > estoque, aceita quantidade <= estoque
        mockMvc.perform(post("/api/cliente/carrinho/itens")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId": %d, "quantidade": 10}
                                """.formatted(produtoId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/cliente/carrinho/itens")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId": %d, "quantidade": 2}
                                """.formatted(produtoId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valorTotal").value(500.00));

        Long enderecoId = objectMapper.readTree(
                mockMvc.perform(get("/api/cliente/enderecos").header("Authorization", "Bearer " + tokenCliente))
                        .andReturn().getResponse().getContentAsString()
        ).get(0).get("id").asLong();

        // 4. Checkout (UC003): senha de confirmação errada -> 401 e estoque intacto (RN06)
        mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enderecoId": %d,
                                  "tipoPagamento": "PIX",
                                  "senhaConfirmacao": "SenhaErrada"
                                }
                                """.formatted(enderecoId)))
                .andExpect(status().isUnauthorized());

        // Pagamento cartão recusado ("RECUSADO") -> 422 e estoque permanece 5 (RN06)
        mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enderecoId": %d,
                                  "tipoPagamento": "CARTAO",
                                  "cartao": {
                                    "numero": "4111111111111111",
                                    "titular": "RECUSADO",
                                    "validade": "12/29",
                                    "cvv": "123"
                                  },
                                  "senhaConfirmacao": "Cliente@123"
                                }
                                """.formatted(enderecoId)))
                .andExpect(status().isUnprocessableEntity());

        int estoqueAntes = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos/" + produtoId)).andReturn().getResponse().getContentAsString()
        ).get("produto").get("estoque").asInt();
        assertEquals(5, estoqueAntes);

        // 5. Checkout aprovado com cartão válido (UC003 + UC017 + UC018)
        MvcResult pedRes = mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enderecoId": %d,
                                  "tipoPagamento": "CARTAO",
                                  "cartao": {
                                    "numero": "4111111111111111",
                                    "titular": "CLIENTE DEMO",
                                    "validade": "12/29",
                                    "cvv": "999"
                                  },
                                  "senhaConfirmacao": "Cliente@123"
                                }
                                """.formatted(enderecoId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APROVADO"))
                .andExpect(jsonPath("$.statusPagamento").value("APROVADO"))
                .andExpect(jsonPath("$.notaFiscal.numero").exists())
                .andReturn();

        Long pedidoId = objectMapper.readTree(pedRes.getResponse().getContentAsString()).get("id").asLong();

        // Estoque caiu para 3 e carrinho foi esvaziado
        int estoqueDepois = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos/" + produtoId)).andReturn().getResponse().getContentAsString()
        ).get("produto").get("estoque").asInt();
        assertEquals(3, estoqueDepois);

        mockMvc.perform(get("/api/cliente/carrinho").header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens.length()").value(0));

        // UC008 4b: produto com pedido vinculado não pode ser excluído
        mockMvc.perform(delete("/api/vendedor/produtos/" + produtoId)
                        .header("Authorization", "Bearer " + tokenVendedor))
                .andExpect(status().isBadRequest());

        // UC009: vendedor consulta suas vendas
        mockMvc.perform(get("/api/vendedor/vendas")
                        .header("Authorization", "Bearer " + tokenVendedor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPeriodo").value(500.00));

        // RF25: não pode avaliar antes da entrega (ainda está APROVADO)
        mockMvc.perform(post("/api/cliente/avaliacoes")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pedidoId": %d, "produtoId": %d, "nota": 5, "comentario": "Top"}
                                """.formatted(pedidoId, produtoId)))
                .andExpect(status().isBadRequest());

        // Vendedor avança APROVADO -> ENVIADO -> ENTREGUE
        mockMvc.perform(patch("/api/vendedor/pedidos/" + pedidoId + "/avancar")
                        .header("Authorization", "Bearer " + tokenVendedor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENVIADO"));

        mockMvc.perform(patch("/api/vendedor/pedidos/" + pedidoId + "/avancar")
                        .header("Authorization", "Bearer " + tokenVendedor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENTREGUE"));

        // Agora RF25 permite avaliar o produto entregue
        mockMvc.perform(post("/api/cliente/avaliacoes")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pedidoId": %d, "produtoId": %d, "nota": 5, "comentario": "Excelente webcam!"}
                                """.formatted(pedidoId, produtoId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nota").value(5));

        // 6. Segundo pedido com Boleto -> cancelado pelo cliente (RF14: repõe estoque e estorna)
        mockMvc.perform(post("/api/cliente/carrinho/itens")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId": %d, "quantidade": 1}
                                """.formatted(produtoId)))
                .andExpect(status().isOk());

        MvcResult ped2Res = mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enderecoId": %d, "tipoPagamento": "BOLETO", "senhaConfirmacao": "Cliente@123"}
                                """.formatted(enderecoId)))
                .andExpect(status().isCreated())
                .andReturn();
        Long pedido2Id = objectMapper.readTree(ped2Res.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/cliente/pedidos/" + pedido2Id + "/cancelar")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.statusPagamento").value("ESTORNADO"));

        // UC018 2b: pedido cancelado não exibe nota fiscal
        mockMvc.perform(get("/api/cliente/pedidos/" + pedido2Id + "/nota-fiscal")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isBadRequest());

        // Estoque voltou para 3 e saldo foi estornado de 250 para 500
        int estoquePosCancel = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos/" + produtoId)).andReturn().getResponse().getContentAsString()
        ).get("produto").get("estoque").asInt();
        assertEquals(3, estoquePosCancel);

        mockMvc.perform(get("/api/cliente/saldo").header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(500.00));

        // 7. Denúncia (UC005 + RN11 + UC005 4b + UC012): duplicada retorna mesmo protocolo
        MvcResult den1 = mockMvc.perform(post("/api/cliente/denuncias")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoAlvo":"PRODUTO","alvoId":%d,"motivo":"Suspeita de fraude","descricao":"Preço suspeito."}
                                """.formatted(produtoId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("EM_ANALISE"))
                .andExpect(jsonPath("$.jaExistiaEmAberto").value(false))
                .andReturn();
        String protocolo = objectMapper.readTree(den1.getResponse().getContentAsString()).get("protocolo").asText();

        mockMvc.perform(post("/api/cliente/denuncias")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoAlvo":"PRODUTO","alvoId":%d,"motivo":"Outro motivo","descricao":"Repetida."}
                                """.formatted(produtoId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.protocolo").value(protocolo))
                .andExpect(jsonPath("$.jaExistiaEmAberto").value(true));

        // Admin suspende anúncio -> desaparece das buscas públicas (RN10)
        mockMvc.perform(post("/api/admin/produtos/" + produtoId + "/suspender")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivo":"Anúncio denunciado e confirmado"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENSO"));

        JsonNode buscaAposSusp = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos").param("termo", "Webcam")).andReturn().getResponse().getContentAsString()
        );
        assertEquals(0, buscaAposSusp.size());
    }

    @Test
    void deveImpedirCompraAcimaDoSaldoDisponivelNaConta() throws Exception {
        String tokenCliente = login("cliente@ahoy.com.br", "Cliente@123");
        String tokenAdmin = login("master@ahoy.com.br", "Master@123");

        // Saldo inicial padrão de R$ 1000,00
        mockMvc.perform(get("/api/cliente/saldo").header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(1000.00));

        JsonNode meCliente = objectMapper.readTree(
                mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenCliente))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.saldo").value(1000.00))
                        .andReturn().getResponse().getContentAsString()
        );
        long clienteId = meCliente.get("id").asLong();

        // Buscar o Fone Bluetooth Ahoy ANC (R$ 349,90)
        JsonNode produtos = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos").param("termo", "Fone Bluetooth"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        long produtoId = produtos.get(0).get("id").asLong();
        int estoqueInicial = produtos.get(0).get("estoque").asInt();

        long enderecoId = objectMapper.readTree(
                mockMvc.perform(get("/api/cliente/enderecos").header("Authorization", "Bearer " + tokenCliente))
                        .andReturn().getResponse().getContentAsString()
        ).get(0).get("id").asLong();

        // 3 unidades = R$ 1.049,70 (> R$ 1.000,00) -> carrinho indica saldo insuficiente e checkout bloqueia
        mockMvc.perform(post("/api/cliente/carrinho/itens")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId": %d, "quantidade": 3}
                                """.formatted(produtoId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valorTotal").value(1049.70))
                .andExpect(jsonPath("$.saldoDisponivel").value(1000.00))
                .andExpect(jsonPath("$.saldoSuficiente").value(false));

        mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enderecoId": %d, "tipoPagamento": "PIX", "senhaConfirmacao": "Cliente@123"}
                                """.formatted(enderecoId)))
                .andExpect(status().isUnprocessableEntity());

        // Estoque e saldo permanecem intactos
        int estoquePosBloqueio = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos/" + produtoId)).andReturn().getResponse().getContentAsString()
        ).get("produto").get("estoque").asInt();
        assertEquals(estoqueInicial, estoquePosBloqueio);

        mockMvc.perform(get("/api/cliente/saldo").header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(1000.00));

        // Reduz para 2 unidades = R$ 699,80 (<= R$ 1.000,00) -> compra aprovada e saldo cai para R$ 300,20
        mockMvc.perform(patch("/api/cliente/carrinho/itens/" + produtoId)
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantidade": 2}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoSuficiente").value(true));

        mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enderecoId": %d, "tipoPagamento": "PIX", "senhaConfirmacao": "Cliente@123"}
                                """.formatted(enderecoId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("APROVADO"));

        mockMvc.perform(get("/api/cliente/saldo").header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(300.20));

        // Tenta comprar mais 1 unidade (R$ 349,90 > R$ 300,20) -> bloqueado
        mockMvc.perform(post("/api/cliente/carrinho/itens")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"produtoId": %d, "quantidade": 1}
                                """.formatted(produtoId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldoSuficiente").value(false));

        mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enderecoId": %d, "tipoPagamento": "BOLETO", "senhaConfirmacao": "Cliente@123"}
                                """.formatted(enderecoId)))
                .andExpect(status().isUnprocessableEntity());

        // Admin ajusta o saldo do cliente para R$ 400,00 e a compra passa com saldo restante de R$ 50,10
        mockMvc.perform(patch("/api/admin/usuarios/" + clienteId + "/saldo")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"saldo": 400.00}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(400.00));

        mockMvc.perform(post("/api/cliente/pedidos")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enderecoId": %d, "tipoPagamento": "BOLETO", "senhaConfirmacao": "Cliente@123"}
                                """.formatted(enderecoId)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/cliente/saldo").header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(50.10));
    }

    @Test
    void deveExigirLeituraNaDenunciaGuardarSuspensaoParaReversaoESumirAoDeixarPassar() throws Exception {
        String tokenCliente = login("cliente@ahoy.com.br", "Cliente@123");
        String tokenAdmin = login("master@ahoy.com.br", "Master@123");

        JsonNode produtos = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos").param("termo", "Teclado"))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        long produtoId = produtos.get(0).get("id").asLong();

        // Cliente abre denúncia -> nasce EM_ANALISE e não lida (lida=false)
        MvcResult denRes = mockMvc.perform(post("/api/cliente/denuncias")
                        .header("Authorization", "Bearer " + tokenCliente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipoAlvo":"PRODUTO","alvoId":%d,"motivo":"Produto enganoso","descricao":"Especificação incorreta no anúncio."}
                                """.formatted(produtoId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("EM_ANALISE"))
                .andExpect(jsonPath("$.lida").value(false))
                .andReturn();
        long denunciaId = objectMapper.readTree(denRes.getResponse().getContentAsString()).get("id").asLong();

        // Sem ler, não pode deixar passar nem suspender
        mockMvc.perform(post("/api/admin/denuncias/" + denunciaId + "/deixar-passar")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/admin/denuncias/" + denunciaId + "/suspender")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivo":"Tentativa sem ler"}
                                """))
                .andExpect(status().isBadRequest());

        // Admin lê a denúncia
        mockMvc.perform(patch("/api/admin/denuncias/" + denunciaId + "/ler")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lida").value(true));

        // Admin suspende pela denúncia -> anúncio é suspenso e denúncia fica guardada como PROCEDENTE
        mockMvc.perform(post("/api/admin/denuncias/" + denunciaId + "/suspender")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivo":"Anúncio com descrição divergente"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCEDENTE"))
                .andExpect(jsonPath("$.alvoSuspenso").value(true));

        assertEquals(0, objectMapper.readTree(
                mockMvc.perform(get("/api/produtos").param("termo", "Teclado")).andReturn().getResponse().getContentAsString()
        ).size());

        JsonNode listaPosSusp = objectMapper.readTree(
                mockMvc.perform(get("/api/admin/denuncias").header("Authorization", "Bearer " + tokenAdmin))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertEquals(1, listaPosSusp.size());
        assertEquals("PROCEDENTE", listaPosSusp.get(0).get("status").asText());

        // Admin volta atrás na decisão -> anúncio é reativado e denúncia volta para análise (lida=true)
        mockMvc.perform(post("/api/admin/denuncias/" + denunciaId + "/reverter")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANALISE"))
                .andExpect(jsonPath("$.lida").value(true))
                .andExpect(jsonPath("$.alvoSuspenso").value(false));

        assertEquals(1, objectMapper.readTree(
                mockMvc.perform(get("/api/produtos").param("termo", "Teclado")).andReturn().getResponse().getContentAsString()
        ).size());

        // Admin decide deixar passar -> denúncia some
        mockMvc.perform(post("/api/admin/denuncias/" + denunciaId + "/deixar-passar")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNoContent());

        JsonNode listaPosPassar = objectMapper.readTree(
                mockMvc.perform(get("/api/admin/denuncias").header("Authorization", "Bearer " + tokenAdmin))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        );
        assertEquals(0, listaPosPassar.size());
    }
}
