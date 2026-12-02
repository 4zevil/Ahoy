# Mapa de Melhorias e Continuidade — Projeto Ahoy

Após varredura completa no backend, frontend, configurações e testes automatizados, o projeto atende integralmente aos requisitos e regras do semestre. Abaixo estão os pontos mapeados para evolução contínua da equipe (priorizados por impacto):

---

## 1. Regras de Negócio e Domínio (Prioridade Alta)

1. **Auditoria de suspensões (UC011 / UC012 — passo 5):**
   - **Estado atual:** `Usuario.motivoSuspensao` e `Produto.motivoSuspensao` guardam apenas o texto do motivo.
   - **Melhoria:** Registrar também `suspensoPorAdminId` e `suspensoEm` (`LocalDateTime`), atendendo literalmente ao requisito *"registra motivo, data e responsável"*.
2. **Pedidos com múltiplos vendedores (Sub-pedidos / Envio parcial):**
   - **Estado atual:** Em `VendedorService.avancarStatusPedidoVendedor`, um vendedor só pode avançar o pedido se **todos** os itens forem dele (pedidos mistos ficam restritos ao Administrador em `AdminController`).
   - **Melhoria:** Controlar o status de entrega por item (`ItemPedido.statusEntrega`) ou desmembrar um checkout multi-loja em um pedido por vendedor.
3. **Integridade do preço no checkout sem depender do cache L1 do Hibernate:**
   - **Estado atual:** `PedidoService.finalizarCompra` aplica lock pessimista via `findByIdForUpdate`, mas o construtor de `Pedido` lê `ic.getProduto().getPreco()` dos itens vindos do `Carrinho`.
   - **Melhoria:** Passar `Map<Long, Produto> produtosTravados` diretamente na montagem dos `ItemPedido` para garantir independência total do contexto de persistência.

---

## 2. Arquitetura, Performance e Boas Práticas (Prioridade Média)

4. **Eliminar consultas N+1 na listagem de produtos:**
   - **Estado atual:** `SharedLookupService.mapearProdutosResumo` executa `calcularMediaPorProduto` e `countByProdutoId` individualmente para cada produto (`1 + 2N` queries).
   - **Melhoria:** Criar uma consulta agregada no `AvaliacaoRepository` com `GROUP BY a.produto.id` trazendo média e contagem em uma única ida ao banco.
5. **Paginação (`Pageable`) nas listagens:**
   - **Estado atual:** `ProdutoController.buscarPublicos`, `AdminController` e `VendedorController.listarVendas` retornam listas completas (`List<...>`).
   - **Melhoria:** Adotar `Pageable` (`page`, `size`, `sort`) no backend e controles de paginação no frontend.
6. **Camadas estritas em `ProdutoController`:**
   - **Estado atual:** `ProdutoController.listarCategoriasAtivas()` injeta `CategoriaRepository` diretamente, embora já exista `CategoriaService.listarAtivas()`.
   - **Melhoria:** Injetar `CategoriaService` no controller (RNF07).
7. **Modularização do Frontend (`app.js`):**
   - **Estado atual:** `src/main/resources/static/js/app.js` centraliza todas as telas (~630 linhas) e ainda utiliza `confirm()` nativo do navegador para exclusão/cancelamento.
   - **Melhoria:** Separar em módulos (`vitrine.js`, `cliente.js`, `vendedor.js`, `admin.js`) e usar o modal do sistema para confirmações, além de adicionar `autocomplete` nos campos de senha em `index.html`.

---

## 3. Segurança, Uploads e Produção (Prioridade Média/Alta antes de Deploy)

8. **Remoção do token de ativação da resposta HTTP (ao ativar SMTP real):**
   - **Estado atual:** `AuthService` e `AdminService` retornam `tokenAtivacao` e `linkAtivacaoSimulado` no JSON para permitir testes sem servidor de e-mail.
   - **Melhoria:** Integrar `JavaMailSender` (ou serviço de e-mail) e não retornar o token na resposta da API em produção.
9. **Limpeza de `SessaoToken` e proteção contra força bruta:**
   - **Estado atual:** Tokens revogados/expirados permanecem na tabela `sessoes_token` e não há *rate limiting* no login.
   - **Melhoria:** Adicionar tarefa agendada (`@Scheduled`) para limpar tokens antigos e limitar tentativas de login/reenvio de ativação.
10. **Validação de imagens por *magic bytes* e limpeza de arquivos órfãos:**
    - **Estado atual:** `UploadService` valida `Content-Type`, extensão e tamanho (5 MB), mas não verifica assinatura binária do arquivo nem apaga imagens antigas quando o produto é excluído/editado.
    - **Melhoria:** Validar *magic bytes* (`PNG`/`JPEG`/`WEBP`) e remover arquivos antigos não referenciados.
11. **Migrações de banco (Flyway) e Swagger/OpenAPI:**
    - Substituir `spring.jpa.hibernate.ddl-auto=update` por migrações **Flyway** ao estabilizar o MySQL.
    - Adicionar `springdoc-openapi-starter-webmvc-ui` para gerar documentação Swagger automática (útil junto ao Postman).
    - Desativar `/h2-console/**` fora do perfil de desenvolvimento e exigir HTTPS (RNF02).

---

## 4. Expansão de Testes e Pequenas Funcionalidades

12. **Novos cenários de teste automatizado:**
    - Teste de concorrência real no checkout (duas requisições simultâneas disputando a última unidade de estoque).
    - Teste de expiração de token de ativação (`UC001 6a` / `UC010 7a`) + `POST /api/auth/reenviar-ativacao`.
    - Teste de tentativa de edição/exclusão de produto por vendedor não dono (`RN08`).
13. **Edição de perfil e endereços:**
    - Adicionar endpoints e telas para editar nome/telefone do usuário e editar endereços existentes do cliente (`ClienteEnderecoService` hoje possui listar, cadastrar e remover).

---

## 5. Convite à Equipe: Testem, Comentem Problemas e Sugiram Melhorias

Antes de fechar a entrega final, **cada integrante deve rodar o projeto localmente e validar pelo menos um fluxo completo**, anotando qualquer falha, dúvida de UX ou sugestão de melhoria (via Issue/PR no GitHub ou no quadro Kanban do grupo).

### Checklist rápido para testes manuais (`http://localhost:8080`)
- [ ] **Visitante / Busca (UC002):** filtrar por nome, categoria, faixa de preço (testar `mín > máx`) e "Em estoque".
- [ ] **Cadastro e Ativação (UC001 / UC006):** cadastrar novo Cliente/Vendedor, tentar logar antes de ativar (deve bloquear) e ativar pelo link simulado.
- [ ] **Carrinho e Checkout (UC003 / UC004 / UC017 / UC018):**
  - Tentar adicionar quantidade maior que o estoque (deve bloquear).
  - Finalizar com senha errada e com cartão titular `RECUSADO` (estoque deve permanecer intacto).
  - Finalizar compra válida (Cartão, PIX ou Boleto) e conferir a **Nota Fiscal** gerada.
  - Cancelar um pedido aprovado e confirmar reposição de estoque; avançar outro até `ENTREGUE` e enviar uma **avaliação** (RF25).
- [ ] **Vendedor (UC007 / UC008 / UC009 / UC019):** cadastrar novo vendedor, validar dados bancários (testar CPF diferente e igual), enviar foto real de produto (`PNG`/`JPG`), filtrar vendas e tentar excluir produto com pedido vinculado.
- [ ] **Administrador (UC010–UC013):** abrir denúncia como Cliente (testar duplicidade), analisar como Admin, suspender anúncio/conta exigindo motivo (confirmar que o anúncio some da vitrine e a conta suspensa é bloqueada) e testar criação de novo Admin como `MASTER`.

### Modelo para comentar bugs ou melhorias encontradas
```markdown
- **Perfil / Tela:** (ex: Vendedor -> Meus Produtos)
- **O que tentei fazer:**
- **Comportamento obtido (ou bug encontrado):**
- **Comportamento esperado / Sugestão de melhoria:**
- **Prioridade:** (Alta / Média / Baixa)
```

