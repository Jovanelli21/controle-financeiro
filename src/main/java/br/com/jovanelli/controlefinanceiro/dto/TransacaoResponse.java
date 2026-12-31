package br.com.jovanelli.controlefinanceiro.dto;

import br.com.jovanelli.controlefinanceiro.model.Transacao;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransacaoResponse(
        Integer id,
        Integer cartaoId,
        String cartaoNome,
        Integer categoriaId,
        String categoriaNome,
        String estabelecimento,
        BigDecimal valor,
        LocalDateTime dataHora,
        String anoMes,
        String origem
) {
    public static TransacaoResponse fromEntity(Transacao t) {
        return new TransacaoResponse(
                t.getId(),
                t.getCartao().getId(),
                t.getCartao().getNome(),
                t.getCategoria() != null ? t.getCategoria().getId() : null,
                t.getCategoria() != null ? t.getCategoria().getNome() : null,
                t.getEstabelecimento(),
                t.getValor(),
                t.getDataHora(),
                t.getAnoMes(),
                t.getOrigem()
        );
    }
}