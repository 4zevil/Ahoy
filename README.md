# Ahoy E-Commerce

Sistema Web de E-Commerce da equipe **Ahoy** (Engenharia de Software — UNIT 2026.2), implementado em **Java + Spring Boot + Spring Data JPA + Spring Security + HTML/CSS/JavaScript**, seguindo o diagrama de classes UML v2, casos de uso **UC001–UC019**, requisitos **RF01–RF25**, **RNF01–RNF07** e regras de negócio **RN01–RN16**.

## Início Rápido (Pasta `_INICIO_RAPIDO_AHOY`)

Para rodar com o mínimo de esforço, abra a pasta **`_INICIO_RAPIDO_AHOY/`** na raiz do projeto:

- **Windows:** clique duas vezes em `rodar.bat` (subir o site), `testar.bat` (rodar os testes) ou `rodar-mysql.bat` (MySQL via Docker).
- **Linux / Mac:** execute `./_INICIO_RAPIDO_AHOY/rodar.sh`, `./_INICIO_RAPIDO_AHOY/rodar.sh test` ou `./_INICIO_RAPIDO_AHOY/rodar.sh mysql`.
- **VS Code:** o projeto inclui `.vscode/` pronto com extensões recomendadas, execução via **F5** e **Tasks** (`Ahoy: Rodar Servidor (H2)` e `Ahoy: Rodar Testes`).
- Consulte [`_INICIO_RAPIDO_AHOY/COMANDOS.txt`](_INICIO_RAPIDO_AHOY/COMANDOS.txt) para o guia visual completo.

Acesse no navegador: `http://localhost:8080`

## Contas de demonstração (DataInitializer)

| Perfil | E-mail | Senha |
|---|---|---|
| Administrador Master | `master@ahoy.com.br` | `Master@123` |
| Vendedor (dados bancários validados) | `vendedor@ahoy.com.br` | `Vendedor@123` |
| Cliente (com endereço cadastrado) | `cliente@ahoy.com.br` | `Cliente@123` |

> Na simulação de pagamento por **cartão**, informe titular `RECUSADO` para testar o fluxo alternativo de transação recusada (UC003 6a) mantendo o estoque inalterado (RN06).
