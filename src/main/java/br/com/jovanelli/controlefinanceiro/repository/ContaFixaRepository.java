package br.com.jovanelli.controlefinanceiro.repository;

import br.com.jovanelli.controlefinanceiro.model.ContaFixa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContaFixaRepository extends JpaRepository<ContaFixa, Integer> {
    List<ContaFixa> findByAtivoTrue();
}