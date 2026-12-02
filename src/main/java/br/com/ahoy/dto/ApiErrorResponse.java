package br.com.ahoy.dto;

import java.time.LocalDateTime;
import java.util.List;

public record ApiErrorResponse(
        String erro,
        int status,
        List<String> detalhes,
        LocalDateTime timestamp
) {
    public ApiErrorResponse(String erro, int status, List<String> detalhes) {
        this(erro, status, detalhes, LocalDateTime.now());
    }
}
