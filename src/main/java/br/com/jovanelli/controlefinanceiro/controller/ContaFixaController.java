package br.com.jovanelli.controlefinanceiro.controller;

import br.com.jovanelli.controlefinanceiro.model.Cartao;
import br.com.jovanelli.controlefinanceiro.model.Categoria;
import br.com.jovanelli.controlefinanceiro.model.ContaFixa;
import br.com.jovanelli.controlefinanceiro.model.Transacao;
import br.com.jovanelli.controlefinanceiro.repository.CartaoRepository;
import br.com.jovanelli.controlefinanceiro.repository.CategoriaRepository;
import br.com.jovanelli.controlefinanceiro.repository.ContaFixaRepository;
import br.com.jovanelli.controlefinanceiro.repository.TransacaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/contas-fixas")
public class ContaFixaController {

    private final ContaFixaRepository contaFixaRepository;
    private final CartaoRepository cartaoRepository;
    private final CategoriaRepository categoriaRepository;
    private final TransacaoRepository transacaoRepository;

    public ContaFixaController(ContaFixaRepository contaFixaRepository,
                               CartaoRepository cartaoRepository,
                               CategoriaRepository categoriaRepository,
                               TransacaoRepository transacaoRepository) {
        this.contaFixaRepository = contaFixaRepository;
        this.cartaoRepository = cartaoRepository;
        this.categoriaRepository = categoriaRepository;
        this.transacaoRepository = transacaoRepository;
    }

    public record ContaFixaRequest(
            Integer cartaoId,
            Integer categoriaId,
            String descricao,
            BigDecimal valor,
            Integer diaVencimento,
            Boolean ativo
    ) {}

    public record ContaFixaResponse(
            Integer id,
            Integer cartaoId,
            String cartaoNome,
            Integer categoriaId,
            String categoriaNome,
            String descricao,
            BigDecimal valor,
            Integer diaVencimento,
            Boolean ativo
    ) {}

    @GetMapping
    public List<ContaFixaResponse> listar() {
        return contaFixaRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContaFixaResponse criar(@RequestBody ContaFixaRequest req) {
        ContaFixa cf = new ContaFixa();
        preencher(cf, req);
        return toResponse(contaFixaRepository.save(cf));
    }

    @PutMapping("/{id}")
    public ContaFixaResponse atualizar(@PathVariable Integer id, @RequestBody ContaFixaRequest req) {
        ContaFixa cf = contaFixaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conta fixa não encontrada."));
        preencher(cf, req);
        return toResponse(contaFixaRepository.save(cf));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Integer id) {
        if (!contaFixaRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conta fixa não encontrada.");
        }
        contaFixaRepository.deleteById(id);
    }

    @PostMapping("/gerar")
    @Transactional
    public Map<String, Object> gerarNoMes(@RequestParam String anoMes) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(anoMes);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Formato inválido para anoMes. Use yyyy-MM.");
        }

        List<ContaFixa> ativas = contaFixaRepository.findByAtivoTrue();
        int lancadas = 0;
        int jaExistentes = 0;

        for (ContaFixa cf : ativas) {
            String hash = "FIXA-" + cf.getId() + "-" + anoMes;
            if (transacaoRepository.existsByHashUnico(hash)) {
                jaExistentes++;
                continue;
            }

            int dia = Math.min(cf.getDiaVencimento(), ym.lengthOfMonth());
            Transacao t = new Transacao();
            t.setCartao(cf.getCartao());
            t.setCategoria(cf.getCategoria());
            t.setEstabelecimento(cf.getDescricao());
            t.setValor(cf.getValor());
            t.setDataHora(ym.atDay(dia).atTime(9, 0));
            t.setOrigem("FIXA");
            t.setHashUnico(hash);

            transacaoRepository.save(t);
            lancadas++;
        }

        return Map.of("lancadas", lancadas, "jaExistentes", jaExistentes);
    }

    private void preencher(ContaFixa cf, ContaFixaRequest req) {
        String descricao = (req.descricao() != null) ? req.descricao().trim() : "";
        if (descricao.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Descrição é obrigatória.");
        }
        Cartao cartao = cartaoRepository.findById(req.cartaoId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cartão não encontrado."));
        Categoria categoria = (req.categoriaId() != null)
                ? categoriaRepository.findById(req.categoriaId()).orElse(null)
                : null;

        cf.setCartao(cartao);
        cf.setCategoria(categoria);
        cf.setDescricao(descricao);
        cf.setValor(req.valor());
        cf.setDiaVencimento(Math.max(1, Math.min(31, req.diaVencimento())));
        cf.setAtivo(req.ativo() == null || req.ativo());
    }

    private ContaFixaResponse toResponse(ContaFixa cf) {
        return new ContaFixaResponse(
                cf.getId(),
                cf.getCartao() != null ? cf.getCartao().getId() : null,
                cf.getCartao() != null ? cf.getCartao().getNome() : null,
                cf.getCategoria() != null ? cf.getCategoria().getId() : null,
                cf.getCategoria() != null ? cf.getCategoria().getNome() : null,
                cf.getDescricao(),
                cf.getValor(),
                cf.getDiaVencimento(),
                cf.getAtivo()
        );
    }
}