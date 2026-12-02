package br.com.ahoy.domain.validation;

import org.springframework.http.HttpStatus;

/**
 * Lançada quando uma regra de negócio (RN) ou um fluxo de exceção dos casos de uso é violado.
 */
public class RegraDeNegocioException extends RuntimeException {
    private final HttpStatus status;

    public RegraDeNegocioException(String mensagem) {
        this(mensagem, HttpStatus.BAD_REQUEST);
    }

    public RegraDeNegocioException(String mensagem, HttpStatus status) {
        super(mensagem);
        this.status = status != null ? status : HttpStatus.BAD_REQUEST;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
