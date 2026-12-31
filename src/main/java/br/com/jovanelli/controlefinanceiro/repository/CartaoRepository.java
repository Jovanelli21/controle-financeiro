package br.com.jovanelli.controlefinanceiro.repository;

import br.com.jovanelli.controlefinanceiro.model.Cartao;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartaoRepository extends JpaRepository<Cartao, Integer> {
}