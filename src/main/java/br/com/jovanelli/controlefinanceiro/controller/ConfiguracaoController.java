package br.com.jovanelli.controlefinanceiro.controller;

import br.com.jovanelli.controlefinanceiro.model.Configuracao;
import br.com.jovanelli.controlefinanceiro.repository.ConfiguracaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping("/api/configuracoes")
public class ConfiguracaoController {

    public static final String CHAVE_DIR_EXPORTACAO = "exportacao.diretorio";
    private final ConfiguracaoRepository repository;

    public ConfiguracaoController(ConfiguracaoRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/exportacao")
    public Map<String, String> obterDiretorio() {
        String valor = repository.findById(CHAVE_DIR_EXPORTACAO)
                .map(Configuracao::getValor)
                .orElse("D:/ControleFinanceiro/Relatorios");
        return Map.of("diretorio", valor);
    }

    @PutMapping("/exportacao")
    public Map<String, String> salvarDiretorio(@RequestBody Map<String, String> body) {
        String novoCaminho = body.getOrDefault("diretorio", "").trim().replace("\\", "/");
        if (novoCaminho.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O caminho não pode ficar vazio.");
        }

        try {
            Files.createDirectories(Path.of(novoCaminho));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caminho inválido ou sem permissão: " + e.getMessage());
        }

        repository.save(new Configuracao(CHAVE_DIR_EXPORTACAO, novoCaminho));
        return Map.of("diretorio", novoCaminho);
    }
}