package br.com.jovanelli.controlefinanceiro.repository;

import br.com.jovanelli.controlefinanceiro.model.Transacao;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TransacaoRepository extends JpaRepository<Transacao, Integer> {

    List<Transacao> findByAnoMesOrderByDataHoraDesc(String anoMes);

    List<Transacao> findByAnoMesAndCartaoIdOrderByDataHoraDesc(String anoMes, Integer cartaoId);

    boolean existsByHashUnico(String hashUnico);
}