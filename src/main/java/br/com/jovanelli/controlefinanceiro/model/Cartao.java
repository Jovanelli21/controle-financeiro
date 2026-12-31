package br.com.jovanelli.controlefinanceiro.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "cartoes")
public class Cartao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 50)
    private String nome;

    @Column(precision = 10, scale = 2)
    private BigDecimal limite;

    @Column(name = "dia_fechamento")
    private Integer diaFechamento;

    public Cartao() {}

    public Cartao(String nome, BigDecimal limite, Integer diaFechamento) {
        this.nome = nome;
        this.limite = limite;
        this.diaFechamento = diaFechamento;
    }

    public Integer getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public BigDecimal getLimite() { return limite; }
    public void setLimite(BigDecimal limite) { this.limite = limite; }
    public Integer getDiaFechamento() { return diaFechamento; }
    public void setDiaFechamento(Integer diaFechamento) { this.diaFechamento = diaFechamento; }
}