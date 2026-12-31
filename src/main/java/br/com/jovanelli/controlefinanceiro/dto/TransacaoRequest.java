package br.com.jovanelli.controlefinanceiro.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransacaoRequest(
        Integer cartaoId,
        Integer categoriaId,
        String estabelecimento,
        BigDecimal valor,
        LocalDateTime dataHora,
        String origem,
        Integer parcelas
) {}