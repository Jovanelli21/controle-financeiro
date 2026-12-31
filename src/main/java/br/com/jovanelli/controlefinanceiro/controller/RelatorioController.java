package br.com.jovanelli.controlefinanceiro.controller;

import br.com.jovanelli.controlefinanceiro.service.RelatorioService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping("/api/relatorios")
public class RelatorioController {

    private final RelatorioService relatorioService;

    public RelatorioController(RelatorioService relatorioService) {
        this.relatorioService = relatorioService;
    }

    @GetMapping("/excel")
    public ResponseEntity<byte[]> baixarExcel(
            @RequestParam(required = false) String anoMes,
            @RequestParam(required = false) Integer cartaoId) throws IOException {

        byte[] arquivo = relatorioService.gerarExcel(anoMes, cartaoId);
        String nome = "relatorio-financeiro" + (anoMes != null ? "-" + anoMes : "") + ".xlsx";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nome + "\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(arquivo);
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> baixarPdf(
            @RequestParam(required = false) String anoMes,
            @RequestParam(required = false) Integer cartaoId) {

        byte[] arquivo = relatorioService.gerarPdf(anoMes, cartaoId);
        String nome = "relatorio-financeiro" + (anoMes != null ? "-" + anoMes : "") + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nome + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(arquivo);
    }

    @PostMapping("/salvar")
    public ResponseEntity salvarRelatorio(
            @RequestParam String tipo,
            @RequestParam(required = false) String anoMes,
            @RequestParam(required = false) Integer cartaoId) throws IOException {

        Path caminho = relatorioService.salvarNoDisco(tipo, anoMes, cartaoId);
        return ResponseEntity.ok(Map.of(
                "mensagem", "Arquivo salvo com sucesso!",
                "caminho", caminho.toAbsolutePath().toString()
        ));
    }
}