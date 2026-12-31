package br.com.jovanelli.controlefinanceiro.service;

import br.com.jovanelli.controlefinanceiro.model.Cartao;
import br.com.jovanelli.controlefinanceiro.model.Transacao;
import br.com.jovanelli.controlefinanceiro.repository.CartaoRepository;
import br.com.jovanelli.controlefinanceiro.repository.TransacaoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;

@Service
public class ImportacaoService {

    private final TransacaoRepository transacaoRepository;
    private final CartaoRepository cartaoRepository;

    public ImportacaoService(TransacaoRepository transacaoRepository, CartaoRepository cartaoRepository) {
        this.transacaoRepository = transacaoRepository;
        this.cartaoRepository = cartaoRepository;
    }

    @Transactional
    public Map<String, Object> importarCsv(Integer cartaoId, MultipartFile arquivo) {
        if (arquivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Arquivo vazio.");
        }

        Cartao cartao = cartaoRepository.findById(cartaoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cartão não encontrado."));

        int importadas = 0;
        int duplicadas = 0;
        int ignoradas = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(arquivo.getInputStream(), StandardCharsets.UTF_8))) {

            String linha = reader.readLine(); // Pula cabeçalho
            if (linha == null) {
                return Map.of("importadas", 0, "duplicadas", 0, "ignoradas", 0);
            }

            String separador = linha.contains(";") ? ";" : ",";

            while ((linha = reader.readLine()) != null) {
                if (linha.isBlank()) continue;

                String[] cols = linha.split(separador);
                if (cols.length < 3) {
                    ignoradas++;
                    continue;
                }

                try {
                    LocalDateTime dataHora = parseData(cols[0].replace("\"", "").trim());
                    String estabelecimento = cols[1].replace("\"", "").trim();
                    BigDecimal valor = parseValor(cols[2].replace("\"", "").trim());

                    if (valor.compareTo(BigDecimal.ZERO) <= 0 || estabelecimento.isBlank()) {
                        ignoradas++;
                        continue;
                    }

                    String hash = gerarHash(cartaoId, dataHora.toLocalDate(), estabelecimento, valor);
                    if (transacaoRepository.existsByHashUnico(hash)) {
                        duplicadas++;
                        continue;
                    }

                    Transacao t = new Transacao();
                    t.setCartao(cartao);
                    t.setEstabelecimento(estabelecimento);
                    t.setValor(valor);
                    t.setDataHora(dataHora);
                    t.setOrigem("CSV");
                    t.setHashUnico(hash);

                    transacaoRepository.save(t);
                    importadas++;
                } catch (Exception e) {
                    ignoradas++;
                }
            }
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erro ao ler CSV: " + e.getMessage());
        }

        return Map.of(
                "importadas", importadas,
                "duplicadas", duplicadas,
                "ignoradas", ignoradas
        );
    }

    private LocalDateTime parseData(String texto) {
        if (texto.contains("/")) {
            DateTimeFormatter fmt = texto.length() == 10
                    ? DateTimeFormatter.ofPattern("dd/MM/yyyy")
                    : DateTimeFormatter.ofPattern("dd/MM/yy");
            return LocalDate.parse(texto, fmt).atTime(12, 0);
        }
        return LocalDate.parse(texto).atTime(12, 0);
    }

    private BigDecimal parseValor(String texto) {
        String limpo = texto.replace("R$", "").replace(" ", "").trim();
        if (limpo.contains(",") && limpo.contains(".")) {
            limpo = limpo.replace(".", "").replace(",", ".");
        } else if (limpo.contains(",")) {
            limpo = limpo.replace(",", ".");
        }
        return new BigDecimal(limpo);
    }

    private String gerarHash(Integer cartaoId, LocalDate data, String estabelecimento, BigDecimal valor) throws Exception {
        String base = cartaoId + "|" + data + "|" + estabelecimento.toLowerCase() + "|" + valor.setScale(2);
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(md.digest(base.getBytes(StandardCharsets.UTF_8)));
    }
}