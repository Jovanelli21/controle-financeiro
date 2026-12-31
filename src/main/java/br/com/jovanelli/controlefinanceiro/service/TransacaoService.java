package br.com.jovanelli.controlefinanceiro.service;

import br.com.jovanelli.controlefinanceiro.dto.TransacaoRequest;
import br.com.jovanelli.controlefinanceiro.dto.TransacaoResponse;
import br.com.jovanelli.controlefinanceiro.model.Cartao;
import br.com.jovanelli.controlefinanceiro.model.Categoria;
import br.com.jovanelli.controlefinanceiro.model.ContaFixa;
import br.com.jovanelli.controlefinanceiro.model.Transacao;
import br.com.jovanelli.controlefinanceiro.repository.CartaoRepository;
import br.com.jovanelli.controlefinanceiro.repository.CategoriaRepository;
import br.com.jovanelli.controlefinanceiro.repository.ContaFixaRepository;
import br.com.jovanelli.controlefinanceiro.repository.TransacaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TransacaoService {

    private static final Pattern PARCELA_PATTERN = Pattern.compile("^(.+?)\\s*\\((\\d+)/(\\d+)\\)$");

    private final TransacaoRepository transacaoRepository;
    private final CartaoRepository cartaoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ContaFixaRepository contaFixaRepository;

    public TransacaoService(TransacaoRepository transacaoRepository,
                            CartaoRepository cartaoRepository,
                            CategoriaRepository categoriaRepository,
                            ContaFixaRepository contaFixaRepository) {
        this.transacaoRepository = transacaoRepository;
        this.cartaoRepository = cartaoRepository;
        this.categoriaRepository = categoriaRepository;
        this.contaFixaRepository = contaFixaRepository;
    }

    public record ResumoCartaoResponse(
            Integer cartaoId,
            String nome,
            BigDecimal limite,
            Integer diaFechamento,
            BigDecimal usadoNoMes,
            BigDecimal comprometidoTotal,
            BigDecimal disponivel
    ) {}

    public record PontoEvolucaoResponse(
            String anoMes,
            BigDecimal real,
            BigDecimal projetadoFixas,
            boolean futuro
    ) {}

    public record ItemPreviaAdiantar(
            Integer id,
            String estabelecimento,
            BigDecimal valor,
            String deMes,
            String paraMes,
            String acao
    ) {}

    public record PreviaAdiantarResponse(
            String mesDestino,
            int totalFuturas,
            int qtdAdiantadas,
            BigDecimal valorAdiantado,
            List<ItemPreviaAdiantar> itens
    ) {}

    private record ParcelaInfo(Transacao transacao, int numero) {}

    public List<TransacaoResponse> listar(String anoMes, Integer cartaoId) {
        return listar(anoMes, cartaoId, "MES");
    }

    public List<TransacaoResponse> listar(String anoMes, Integer cartaoId, String modo) {
        List<Transacao> lista = transacaoRepository.findAll();
        boolean porFatura = "FATURA".equalsIgnoreCase(modo);
        YearMonth ymFiltro = (anoMes != null && !anoMes.isBlank()) ? YearMonth.parse(anoMes) : null;

        return lista.stream()
                .filter(t -> cartaoId == null || (t.getCartao() != null && cartaoId.equals(t.getCartao().getId())))
                .filter(t -> ymFiltro == null || pertenceAoPeriodo(t, ymFiltro, porFatura))
                .sorted((a, b) -> {
                    if (a.getDataHora() == null && b.getDataHora() == null) return 0;
                    if (a.getDataHora() == null) return 1;
                    if (b.getDataHora() == null) return -1;
                    return b.getDataHora().compareTo(a.getDataHora());
                })
                .map(this::toResponse)
                .toList();
    }

    public List<ResumoCartaoResponse> resumoCartoes(String anoMes, String modo) {
        boolean porFatura = "FATURA".equalsIgnoreCase(modo);
        YearMonth ym = (anoMes != null && !anoMes.isBlank()) ? YearMonth.parse(anoMes) : YearMonth.now();
        YearMonth mesHoje = YearMonth.now();

        List<Cartao> cartoes = cartaoRepository.findAll();
        List<Transacao> todas = transacaoRepository.findAll();

        return cartoes.stream().map(c -> {
            BigDecimal usadoNoMes = BigDecimal.ZERO;
            BigDecimal comprometidoTotal = BigDecimal.ZERO;

            for (Transacao t : todas) {
                if (t.getCartao() == null || !c.getId().equals(t.getCartao().getId())) continue;
                if (t.getDataHora() == null) continue;

                if (pertenceAoPeriodo(t, ym, porFatura)) {
                    usadoNoMes = usadoNoMes.add(t.getValor());
                }

                YearMonth mesTx = calcularMesCompetencia(t.getDataHora(), c.getDiaFechamento(), porFatura);
                if (!mesTx.isBefore(mesHoje)) {
                    comprometidoTotal = comprometidoTotal.add(t.getValor());
                }
            }

            BigDecimal limite = c.getLimite() != null ? c.getLimite() : BigDecimal.ZERO;
            BigDecimal disponivel = limite.subtract(comprometidoTotal);

            return new ResumoCartaoResponse(
                    c.getId(),
                    c.getNome(),
                    limite,
                    c.getDiaFechamento(),
                    usadoNoMes,
                    comprometidoTotal,
                    disponivel
            );
        }).toList();
    }

    public List<PontoEvolucaoResponse> evolucao(String anoMesBase, Integer cartaoId, String modo) {
        boolean porFatura = "FATURA".equalsIgnoreCase(modo);
        YearMonth base = (anoMesBase != null && !anoMesBase.isBlank()) ? YearMonth.parse(anoMesBase) : YearMonth.now();
        List<Transacao> todas = transacaoRepository.findAll();
        List<ContaFixa> fixasAtivas = contaFixaRepository.findByAtivoTrue();
        Set<String> hashesExistentes = new HashSet<>();

        for (Transacao t : todas) {
            if (t.getHashUnico() != null) {
                hashesExistentes.add(t.getHashUnico());
            }
        }

        List<PontoEvolucaoResponse> resultado = new ArrayList<>();
        for (int offset = -6; offset <= 3; offset++) {
            YearMonth ym = base.plusMonths(offset);
            String ymStr = ym.toString();

            BigDecimal totalReal = todas.stream()
                    .filter(t -> cartaoId == null || (t.getCartao() != null && cartaoId.equals(t.getCartao().getId())))
                    .filter(t -> pertenceAoPeriodo(t, ym, porFatura))
                    .map(Transacao::getValor)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal fixasProjetadas = BigDecimal.ZERO;
            boolean isFuturo = ym.isAfter(base);
            if (isFuturo) {
                for (ContaFixa cf : fixasAtivas) {
                    if (cartaoId != null && (cf.getCartao() == null || !cartaoId.equals(cf.getCartao().getId()))) {
                        continue;
                    }
                    String hash = "FIXA-" + cf.getId() + "-" + ymStr;
                    if (!hashesExistentes.contains(hash)) {
                        fixasProjetadas = fixasProjetadas.add(cf.getValor());
                    }
                }
            }

            resultado.add(new PontoEvolucaoResponse(ymStr, totalReal, fixasProjetadas, isFuturo));
        }

        return resultado;
    }

    @Transactional
    public TransacaoResponse criar(TransacaoRequest req) {
        Cartao cartao = cartaoRepository.findById(req.cartaoId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cartão não encontrado."));

        Categoria categoria = (req.categoriaId() != null)
                ? categoriaRepository.findById(req.categoriaId()).orElse(null)
                : null;

        LocalDateTime dataBase = (req.dataHora() != null) ? req.dataHora() : LocalDateTime.now();
        String origem = (req.origem() != null && !req.origem().isBlank()) ? req.origem() : "MANUAL";
        int totalParcelas = (req.parcelas() != null && req.parcelas() > 1) ? req.parcelas() : 1;

        BigDecimal valorParcela = req.valor().divide(BigDecimal.valueOf(totalParcelas), 2, RoundingMode.HALF_UP);
        BigDecimal diferencaCentavos = req.valor().subtract(valorParcela.multiply(BigDecimal.valueOf(totalParcelas)));

        Transacao primeira = null;

        for (int i = 0; i < totalParcelas; i++) {
            Transacao t = new Transacao();
            t.setCartao(cartao);
            t.setCategoria(categoria);
            t.setOrigem(origem);
            t.setDataHora(dataBase.plusMonths(i));

            String nome = (totalParcelas > 1)
                    ? req.estabelecimento().trim() + " (" + (i + 1) + "/" + totalParcelas + ")"
                    : req.estabelecimento().trim();
            t.setEstabelecimento(nome);

            BigDecimal valorAtual = (i == 0) ? valorParcela.add(diferencaCentavos) : valorParcela;
            t.setValor(valorAtual);

            Transacao salva = transacaoRepository.saveAndFlush(t);
            if (i == 0) primeira = salva;
        }

        return toResponse(primeira);
    }

    @Transactional
    public TransacaoResponse atualizar(Integer id, TransacaoRequest req) {
        Transacao t = transacaoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transação não encontrada."));

        Cartao cartao = cartaoRepository.findById(req.cartaoId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cartão não encontrado."));

        Categoria categoria = (req.categoriaId() != null)
                ? categoriaRepository.findById(req.categoriaId()).orElse(null)
                : null;

        t.setCartao(cartao);
        t.setCategoria(categoria);
        t.setEstabelecimento(req.estabelecimento().trim());
        t.setValor(req.valor());
        if (req.dataHora() != null) {
            t.setDataHora(req.dataHora());
        }

        return toResponse(transacaoRepository.saveAndFlush(t));
    }

    public PreviaAdiantarResponse previaAdiantarParcelas(Integer id, int quantidade) {
        if (quantidade < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A quantidade deve ser pelo menos 1.");
        }

        Transacao base = transacaoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transação não encontrada."));
        YearMonth mesAlvo = YearMonth.from(base.getDataHora());
        List<ParcelaInfo> futuras = buscarParcelasFuturas(base);

        if (futuras.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Não há parcelas futuras para adiantar nesta compra.");
        }

        int qtdAdiantadas = Math.min(quantidade, futuras.size());
        BigDecimal valorAdiantado = BigDecimal.ZERO;
        List<ItemPreviaAdiantar> itens = new ArrayList<>();

        for (int i = 0; i < futuras.size(); i++) {
            Transacao t = futuras.get(i).transacao();
            YearMonth deMes = YearMonth.from(t.getDataHora());
            if (i < qtdAdiantadas) {
                valorAdiantado = valorAdiantado.add(t.getValor());
                itens.add(new ItemPreviaAdiantar(
                        t.getId(), t.getEstabelecimento(), t.getValor(),
                        deMes.toString(), mesAlvo.toString(), "ADIANTAR"
                ));
            } else {
                YearMonth paraMes = deMes.minusMonths(qtdAdiantadas);
                itens.add(new ItemPreviaAdiantar(
                        t.getId(), t.getEstabelecimento(), t.getValor(),
                        deMes.toString(), paraMes.toString(), "ANTECIPAR_FILA"
                ));
            }
        }

        return new PreviaAdiantarResponse(mesAlvo.toString(), futuras.size(), qtdAdiantadas, valorAdiantado, itens);
    }

    @Transactional
    public Map<String, Object> adiantarParcelas(Integer id, int quantidade) {
        if (quantidade < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A quantidade deve ser pelo menos 1.");
        }

        Transacao base = transacaoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transação não encontrada."));
        YearMonth mesAlvo = YearMonth.from(base.getDataHora());
        List<ParcelaInfo> futuras = buscarParcelasFuturas(base);

        if (futuras.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Não há parcelas futuras para adiantar nesta compra.");
        }

        int qtdAdiantadas = Math.min(quantidade, futuras.size());

        for (int i = 0; i < qtdAdiantadas; i++) {
            Transacao t = futuras.get(i).transacao();
            int dia = Math.min(t.getDataHora().getDayOfMonth(), mesAlvo.lengthOfMonth());
            t.setDataHora(mesAlvo.atDay(dia).atTime(t.getDataHora().toLocalTime()));
            transacaoRepository.save(t);
        }

        int deslocadas = 0;
        for (int i = qtdAdiantadas; i < futuras.size(); i++) {
            Transacao t = futuras.get(i).transacao();
            t.setDataHora(t.getDataHora().minusMonths(qtdAdiantadas));
            transacaoRepository.save(t);
            deslocadas++;
        }

        return Map.of(
                "adiantadas", qtdAdiantadas,
                "deslocadas", deslocadas,
                "mesDestino", mesAlvo.toString()
        );
    }

    @Transactional
    public void excluir(Integer id) {
        if (!transacaoRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Transação não encontrada.");
        }
        transacaoRepository.deleteById(id);
    }

    private List<ParcelaInfo> buscarParcelasFuturas(Transacao base) {
        Matcher matcherBase = PARCELA_PATTERN.matcher(base.getEstabelecimento().trim());
        if (!matcherBase.matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Esta transação não possui formato de parcela (ex.: Compra (1/5)).");
        }

        String nomeBase = matcherBase.group(1).trim();
        int totalParcelas = Integer.parseInt(matcherBase.group(3));
        YearMonth mesAlvo = YearMonth.from(base.getDataHora());
        Integer cartaoId = base.getCartao().getId();

        return transacaoRepository.findAll().stream()
                .filter(t -> t.getCartao() != null && cartaoId.equals(t.getCartao().getId()))
                .filter(t -> t.getDataHora() != null && YearMonth.from(t.getDataHora()).isAfter(mesAlvo))
                .map(t -> {
                    Matcher m = PARCELA_PATTERN.matcher(t.getEstabelecimento().trim());
                    if (m.matches()
                            && m.group(1).trim().equalsIgnoreCase(nomeBase)
                            && Integer.parseInt(m.group(3)) == totalParcelas) {
                        return new ParcelaInfo(t, Integer.parseInt(m.group(2)));
                    }
                    return null;
                })
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingInt(ParcelaInfo::numero))
                .toList();
    }

    private boolean pertenceAoPeriodo(Transacao t, YearMonth ym, boolean porFatura) {
        if (t.getDataHora() == null) return false;
        if (!porFatura || t.getCartao() == null || t.getCartao().getDiaFechamento() == null) {
            return YearMonth.from(t.getDataHora()).equals(ym);
        }
        return calcularMesCompetencia(t.getDataHora(), t.getCartao().getDiaFechamento(), true).equals(ym);
    }

    private YearMonth calcularMesCompetencia(LocalDateTime dataHora, Integer diaFechamento, boolean porFatura) {
        YearMonth ym = YearMonth.from(dataHora);
        if (!porFatura || diaFechamento == null) {
            return ym;
        }
        int corte = Math.min(Math.max(diaFechamento, 1), ym.lengthOfMonth());
        if (dataHora.getDayOfMonth() > corte) {
            return ym.plusMonths(1);
        }
        return ym;
    }

    private TransacaoResponse toResponse(Transacao t) {
        return new TransacaoResponse(
                t.getId(),
                t.getCartao() != null ? t.getCartao().getId() : null,
                t.getCartao() != null ? t.getCartao().getNome() : null,
                t.getCategoria() != null ? t.getCategoria().getId() : null,
                t.getCategoria() != null ? t.getCategoria().getNome() : null,
                t.getEstabelecimento(),
                t.getValor(),
                t.getDataHora(),
                t.getAnoMes(),
                t.getOrigem()
        );
    }
}