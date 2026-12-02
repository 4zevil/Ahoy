package br.com.ahoy.dto;

import br.com.ahoy.domain.enums.NivelAcesso;
import br.com.ahoy.domain.enums.StatusConta;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public final class AuthDtos {
    private AuthDtos() {}

    public record EnderecoRequest(
            @NotBlank String logradouro,
            @NotBlank String numero,
            String complemento,
            @NotBlank String bairro,
            @NotBlank String cidade,
            @NotBlank String uf,
            @NotBlank String cep
    ) {}

    public record EnderecoResponse(
            Long id,
            String logradouro,
            String numero,
            String complemento,
            String bairro,
            String cidade,
            String uf,
            String cep,
            String formatado
    ) {}

    public record CadastroClienteRequest(
            @NotBlank String nome,
            @NotBlank String email,
            @NotBlank String senha,
            @NotBlank String confirmacaoSenha,
            @NotBlank String cpf,
            @NotBlank String telefone,
            @Valid EnderecoRequest endereco
    ) {}

    public record CadastroVendedorRequest(
            @NotBlank String nome,
            @NotBlank String nomeLoja,
            @NotBlank String email,
            @NotBlank String senha,
            @NotBlank String confirmacaoSenha,
            @NotBlank String cpf,
            @NotBlank String telefone,
            @Valid EnderecoRequest endereco
    ) {}

    public record LoginRequest(
            @NotBlank String email,
            @NotBlank String senha,
            String perfilEsperado
    ) {}

    public record ReenviarAtivacaoRequest(@NotBlank String email) {}

    public record AtivarAdminRequest(
            @NotBlank String token,
            @NotBlank String senha,
            @NotBlank String confirmacaoSenha
    ) {}

    public record AlterarSenhaRequest(
            @NotBlank String senhaAtual,
            @NotBlank String novaSenha,
            @NotBlank String confirmacaoNovaSenha
    ) {}

    public record CadastroAdminRequest(
            @NotBlank String nome,
            @NotBlank String email,
            NivelAcesso nivelAcesso
    ) {}

    public record CadastroResponse(
            Long usuarioId,
            String nome,
            String email,
            String perfil,
            StatusConta status,
            String tokenAtivacao,
            String linkAtivacaoSimulado,
            String mensagem
    ) {}

    public record AtualizarSaldoRequest(
            @NotNull @DecimalMin("0.00") BigDecimal saldo
    ) {}

    public record SaldoResponse(BigDecimal saldo) {}

    public record LoginResponse(
            String token,
            Long usuarioId,
            String nome,
            String email,
            String perfil,
            NivelAcesso nivelAcesso,
            Boolean dadosBancariosValidados,
            String nomeLoja,
            BigDecimal saldo
    ) {}

    public record UsuarioResumoResponse(
            Long id,
            String nome,
            String email,
            String cpf,
            String telefone,
            String perfil,
            StatusConta status,
            String motivoSuspensao,
            String nomeLoja,
            Boolean dadosBancariosValidados,
            NivelAcesso nivelAcesso,
            BigDecimal saldo
    ) {}
}
