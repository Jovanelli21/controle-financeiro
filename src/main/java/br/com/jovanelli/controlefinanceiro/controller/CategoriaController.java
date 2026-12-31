package br.com.jovanelli.controlefinanceiro.controller;

import br.com.jovanelli.controlefinanceiro.model.Categoria;
import br.com.jovanelli.controlefinanceiro.model.Transacao;
import br.com.jovanelli.controlefinanceiro.repository.CategoriaRepository;
import br.com.jovanelli.controlefinanceiro.repository.TransacaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/categorias")
public class CategoriaController {

    private final CategoriaRepository categoriaRepository;
    private final TransacaoRepository transacaoRepository;

    public CategoriaController(CategoriaRepository categoriaRepository,
                               TransacaoRepository transacaoRepository) {
        this.categoriaRepository = categoriaRepository;
        this.transacaoRepository = transacaoRepository;
    }

    @GetMapping
    public List<Categoria> listar() {
        return categoriaRepository.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Categoria criar(@RequestBody Categoria req) {
        String nome = (req.getNome() != null) ? req.getNome().trim() : "";
        if (nome.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O nome da categoria é obrigatório.");
        }
        Categoria nova = new Categoria();
        nova.setNome(nome);
        return categoriaRepository.save(nova);
    }

    @PutMapping("/{id}")
    public Categoria atualizar(@PathVariable Integer id, @RequestBody Categoria req) {
        Categoria existente = categoriaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria não encontrada."));

        String nome = (req.getNome() != null) ? req.getNome().trim() : "";
        if (nome.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O nome da categoria é obrigatório.");
        }

        existente.setNome(nome);
        return categoriaRepository.save(existente);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void excluir(@PathVariable Integer id) {
        if (!categoriaRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Categoria não encontrada.");
        }

        List<Transacao> vinculadas = transacaoRepository.findAll().stream()
                .filter(t -> t.getCategoria() != null && id.equals(t.getCategoria().getId()))
                .toList();

        for (Transacao t : vinculadas) {
            t.setCategoria(null);
            transacaoRepository.save(t);
        }

        categoriaRepository.deleteById(id);
    }
}