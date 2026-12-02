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

        // Estoque voltou para 3
        int estoquePosCancel = objectMapper.readTree(
                mockMvc.perform(get("/api/produtos/" + produtoId)).andReturn().getResponse().getContentAsString()
        ).get("produto").get("estoque").asInt();
        assertEquals(3, estoquePosCancel);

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
}
