package br.com.jovanelli.controlefinanceiro.repository;

import br.com.jovanelli.controlefinanceiro.model.Categoria;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Integer> {
}