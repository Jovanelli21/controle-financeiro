package br.com.jovanelli.controlefinanceiro.controller;

import br.com.jovanelli.controlefinanceiro.model.Cartao;
import br.com.jovanelli.controlefinanceiro.model.Transacao;
import br.com.jovanelli.controlefinanceiro.repository.CartaoRepository;
import br.com.jovanelli.controlefinanceiro.repository.TransacaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/cartoes")
public class CartaoController {

    private final CartaoRepository cartaoRepository;
    private final TransacaoRepository transacaoRepository;

    public CartaoController(CartaoRepository cartaoRepository,
                            TransacaoRepository transacaoRepository) {
        this.cartaoRepository = cartaoRepository;
        this.transacaoRepository = transacaoRepository;
    }

    @GetMapping
    public List<Cartao> listar() {
        return cartaoRepository.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Cartao criar(@RequestBody Cartao req) {
        String nome = (req.getNome() != null) ? req.getNome().trim() : "";
        if (nome.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O nome do cartão é obrigatório.");
        }
        Cartao novo = new Cartao();
        novo.setNome(nome);
        novo.setLimite(req.getLimite());
        novo.setDiaFechamento(req.getDiaFechamento());
        return cartaoRepository.save(novo);
    }

    @PutMapping("/{id}")
    public Cartao atualizar(@PathVariable Integer id, @RequestBody Cartao req) {
        Cartao existente = cartaoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cartão não encontrado."));

        String nome = (req.getNome() != null) ? req.getNome().trim() : "";
        if (nome.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O nome do cartão é obrigatório.");
        }

        existente.setNome(nome);
        existente.setLimite(req.getLimite());
        existente.setDiaFechamento(req.getDiaFechamento());
        return cartaoRepository.save(existente);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void excluir(@PathVariable Integer id) {
        if (!cartaoRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cartão não encontrado.");
        }

        // Remove transações vinculadas para evitar erro de FK no SQL Server
        List<Transacao> vinculadas = transacaoRepository.findAll().stream()
                .filter(t -> t.getCartao() != null && id.equals(t.getCartao().getId()))
                .toList();

        if (!vinculadas.isEmpty()) {
            transacaoRepository.deleteAll(vinculadas);
        }

        cartaoRepository.deleteById(id);
    }
}