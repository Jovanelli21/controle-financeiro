package br.com.jovanelli.controlefinanceiro.controller;

import br.com.jovanelli.controlefinanceiro.dto.TransacaoRequest;
import br.com.jovanelli.controlefinanceiro.dto.TransacaoResponse;
import br.com.jovanelli.controlefinanceiro.service.TransacaoService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/transacoes")
public class TransacaoController {

    private final TransacaoService transacaoService;

    public TransacaoController(TransacaoService transacaoService) {
        this.transacaoService = transacaoService;
    }

    @GetMapping
    public List<TransacaoResponse> listar(
            @RequestParam(required = false) String anoMes,
            @RequestParam(required = false) Integer cartaoId,
            @RequestParam(defaultValue = "MES") String modo) {
        return transacaoService.listar(anoMes, cartaoId, modo);
    }

    @GetMapping("/resumo-cartoes")
    public List<TransacaoService.ResumoCartaoResponse> resumoCartoes(
            @RequestParam(required = false) String anoMes,
            @RequestParam(defaultValue = "MES") String modo) {
        return transacaoService.resumoCartoes(anoMes, modo);
    }

    @GetMapping("/evolucao")
    public List<TransacaoService.PontoEvolucaoResponse> evolucao(
            @RequestParam(required = false) String anoMes,
            @RequestParam(required = false) Integer cartaoId,
            @RequestParam(defaultValue = "MES") String modo) {
        return transacaoService.evolucao(anoMes, cartaoId, modo);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransacaoResponse criar(@RequestBody TransacaoRequest request) {
        return transacaoService.criar(request);
    }

    @PutMapping("/{id}")
    public TransacaoResponse atualizar(@PathVariable Integer id, @RequestBody TransacaoRequest request) {
        return transacaoService.atualizar(id, request);
    }

    @GetMapping("/{id}/adiantar/previa")
    public TransacaoService.PreviaAdiantarResponse previaAdiantar(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "1") int quantidade) {
        return transacaoService.previaAdiantarParcelas(id, quantidade);
    }

    @PostMapping("/{id}/adiantar")
    public Map<String, Object> adiantar(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "1") int quantidade) {
        return transacaoService.adiantarParcelas(id, quantidade);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Integer id) {
        transacaoService.excluir(id);
    }
}