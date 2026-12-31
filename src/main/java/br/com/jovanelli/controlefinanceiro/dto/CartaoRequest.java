package br.com.jovanelli.controlefinanceiro.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record CartaoRequest(
        @NotBlank(message = "O nome do cartão é obrigatório")
        String nome,

        @Positive(message = "O limite deve ser maior que zero")
        BigDecimal limite,

        @Min(1) @Max(31)
        Integer diaFechamento
) {}