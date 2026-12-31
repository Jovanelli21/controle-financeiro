package br.com.jovanelli.controlefinanceiro.controller;

import br.com.jovanelli.controlefinanceiro.service.ImportacaoService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/importacoes")
public class ImportacaoController {

    private final ImportacaoService importacaoService;

    public ImportacaoController(ImportacaoService importacaoService) {
        this.importacaoService = importacaoService;
    }

    @PostMapping(value = "/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> importarCsv(
            @RequestParam Integer cartaoId,
            @RequestParam("arquivo") MultipartFile arquivo) {
        return importacaoService.importarCsv(cartaoId, arquivo);
    }
}