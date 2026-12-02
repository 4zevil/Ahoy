package br.com.ahoy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AuthEAdminFluxoTest {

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
    void deveExecutarCadastroAtivacaoLoginLogoutEUnicidade() throws Exception {
        String payloadCliente = """
                {
                  "nome": "Lucas Ferreira",
                  "email": "lucas.teste@ahoy.com.br",
                  "senha": "Senha123",
                  "confirmacaoSenha": "Senha123",
                  "cpf": "39053344705",
                  "telefone": "79998887766",
                  "endereco": {
                    "logradouro": "Rua das Flores",
                    "numero": "55",
                    "complemento": "",
                    "bairro": "Centro",
                    "cidade": "Aracaju",
                    "uf": "SE",
                    "cep": "49010000"
                  }
                }
                """;

        MvcResult cadRes = mockMvc.perform(post("/api/auth/cadastro/cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadCliente))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andReturn();

        String tokenAtivacao = objectMapper.readTree(cadRes.getResponse().getContentAsString())
                .get("tokenAtivacao").asText();

        // RN01: e-mail duplicado deve falhar com 409
        mockMvc.perform(post("/api/auth/cadastro/cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadCliente))
                .andExpect(status().isConflict());

        // UC014 4b: conta PENDENTE não faz login
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"lucas.teste@ahoy.com.br","senha":"Senha123"}
                                """))
                .andExpect(status().isForbidden());

        // Ativação via link simulado (RF02)
        mockMvc.perform(get("/api/auth/ativar").param("token", tokenAtivacao))
                .andExpect(status().isOk());

        String bearerToken = login("lucas.teste@ahoy.com.br", "Senha123");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("CLIENTE"));

        // RF04: logout revoga o token imediatamente
        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + bearerToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveRestringirCadastroDeAdminAoMasterERespeitarSuspensaoRN14RN15RN16() throws Exception {
        String tokenMaster = login("master@ahoy.com.br", "Master@123");

        // RN16: cliente não acessa denúncias administrativas
        String tokenCliente = login("cliente@ahoy.com.br", "Cliente@123");
        mockMvc.perform(get("/api/admin/denuncias")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isForbidden());

        // Admin acessa denúncias sem filtros e com filtros (PRODUTO / VENDEDOR / status)
        mockMvc.perform(get("/api/admin/denuncias")
                        .header("Authorization", "Bearer " + tokenMaster))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/denuncias")
                        .param("tipoAlvo", "PRODUTO")
                        .param("status", "EM_ANALISE")
                        .header("Authorization", "Bearer " + tokenMaster))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/denuncias")
                        .param("tipoAlvo", "VENDEDOR")
                        .header("Authorization", "Bearer " + tokenMaster))
                .andExpect(status().isOk());

        // UC010: Master pré-cadastra um admin COMUM
        MvcResult novoAdmRes = mockMvc.perform(post("/api/admin/administradores")
                        .header("Authorization", "Bearer " + tokenMaster)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Moderador 1","email":"mod1@ahoy.com.br","nivelAcesso":"COMUM"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String tokenAtivAdmin = objectMapper.readTree(novoAdmRes.getResponse().getContentAsString())
                .get("tokenAtivacao").asText();

        mockMvc.perform(post("/api/auth/ativar-admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","senha":"Admin123","confirmacaoSenha":"Admin123"}
                                """.formatted(tokenAtivAdmin)))
                .andExpect(status().isOk());

        String tokenComum = login("mod1@ahoy.com.br", "Admin123");

        // RN13: Admin COMUM não pode cadastrar outro admin
        mockMvc.perform(post("/api/admin/administradores")
                        .header("Authorization", "Bearer " + tokenComum)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Outro","email":"outro@ahoy.com.br","nivelAcesso":"COMUM"}
                                """))
                .andExpect(status().isForbidden());

        // UC011: buscar ID do cliente demo e tentar suspender sem motivo (RN15) -> 400
        MvcResult usuariosRes = mockMvc.perform(get("/api/admin/usuarios")
                        .header("Authorization", "Bearer " + tokenComum))
                .andExpect(status().isOk())
                .andReturn();

        Long clienteId = null;
        for (JsonNode n : objectMapper.readTree(usuariosRes.getResponse().getContentAsString())) {
            if ("cliente@ahoy.com.br".equals(n.get("email").asText())) {
                clienteId = n.get("id").asLong();
            }
        }

        mockMvc.perform(post("/api/admin/usuarios/" + clienteId + "/suspender")
                        .header("Authorization", "Bearer " + tokenComum)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivo":"   "}
                                """))
                .andExpect(status().isBadRequest());

        // Suspende com motivo válido -> bloqueia token existente e novo login (RN14)
        mockMvc.perform(post("/api/admin/usuarios/" + clienteId + "/suspender")
                        .header("Authorization", "Bearer " + tokenComum)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"motivo":"Atividade fraudulenta confirmada"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENSA"));

        mockMvc.perform(get("/api/cliente/enderecos")
                        .header("Authorization", "Bearer " + tokenCliente))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cliente@ahoy.com.br","senha":"Cliente@123"}
                                """))
                .andExpect(status().isForbidden());
    }
}
