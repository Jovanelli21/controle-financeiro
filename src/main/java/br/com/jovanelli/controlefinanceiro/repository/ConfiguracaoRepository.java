package br.com.jovanelli.controlefinanceiro.repository;

import br.com.jovanelli.controlefinanceiro.model.Configuracao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfiguracaoRepository extends JpaRepository<Configuracao, String> {
}