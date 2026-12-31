package br.com.jovanelli.controlefinanceiro.service;

import br.com.jovanelli.controlefinanceiro.dto.TransacaoResponse;
import br.com.jovanelli.controlefinanceiro.model.Configuracao;
import br.com.jovanelli.controlefinanceiro.repository.ConfiguracaoRepository;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class RelatorioService {

    private final TransacaoService transacaoService;
    private final ConfiguracaoRepository configuracaoRepository;
    private final DateTimeFormatter fmtData = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final NumberFormat fmtMoeda = NumberFormat.getCurrencyInstance(Locale.of("pt", "BR"));

    @Value("${app.exportacao.diretorio:D:/ControleFinanceiro/Relatorios}")
    private String diretorioPadrao;

    public RelatorioService(TransacaoService transacaoService,
                            ConfiguracaoRepository configuracaoRepository) {
        this.transacaoService = transacaoService;
        this.configuracaoRepository = configuracaoRepository;
    }

    public Path salvarNoDisco(String tipo, String anoMes, Integer cartaoId) throws IOException {
        byte[] conteudo;
        String extensao;

        if ("excel".equalsIgnoreCase(tipo)) {
            conteudo = gerarExcel(anoMes, cartaoId);
            extensao = "xlsx";
        } else if ("pdf".equalsIgnoreCase(tipo)) {
            conteudo = gerarPdf(anoMes, cartaoId);
            extensao = "pdf";
        } else {
            throw new IllegalArgumentException("Tipo inválido: " + tipo);
        }

        String diretorioAtual = configuracaoRepository.findById("exportacao.diretorio")
                .map(Configuracao::getValor)
                .orElse(diretorioPadrao);

        String pastaPeriodo = (anoMes != null && !anoMes.isBlank()) ? anoMes : "geral";
        Path pastaDestino = Path.of(diretorioAtual, pastaPeriodo);
        Files.createDirectories(pastaDestino);

        String carimbo = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String nomeArquivo = "relatorio-" + pastaPeriodo + "-" + carimbo + "." + extensao;

        Path caminhoCompleto = pastaDestino.resolve(nomeArquivo);
        Files.write(caminhoCompleto, conteudo);
        return caminhoCompleto;
    }

    public byte[] gerarExcel(String anoMes, Integer cartaoId) throws IOException {
        List<TransacaoResponse> transacoes = transacaoService.listar(anoMes, cartaoId, "MES");

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Transações");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle moedaStyle = workbook.createCellStyle();
            DataFormat dataFormat = workbook.createDataFormat();
            moedaStyle.setDataFormat(dataFormat.getFormat("R$ #,##0.00"));

            CellStyle totalLabelStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            totalLabelStyle.setFont(boldFont);

            CellStyle totalValorStyle = workbook.createCellStyle();
            totalValorStyle.setFont(boldFont);
            totalValorStyle.setDataFormat(dataFormat.getFormat("R$ #,##0.00"));

            String[] colunas = {"ID", "Data/Hora", "Estabelecimento", "Cartão", "Categoria", "Origem", "Valor"};
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < colunas.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(colunas[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            BigDecimal total = BigDecimal.ZERO;
            for (TransacaoResponse t : transacoes) {
                Row row = sheet.createRow(rowIdx++);
                row.createCell(0).setCellValue(t.id());
                row.createCell(1).setCellValue(t.dataHora() != null ? t.dataHora().format(fmtData) : "-");
                row.createCell(2).setCellValue(t.estabelecimento());
                row.createCell(3).setCellValue(t.cartaoNome());
                row.createCell(4).setCellValue(t.categoriaNome() != null ? t.categoriaNome() : "Sem categoria");
                row.createCell(5).setCellValue(t.origem());

                org.apache.poi.ss.usermodel.Cell cellValor = row.createCell(6);
                cellValor.setCellValue(t.valor().doubleValue());
                cellValor.setCellStyle(moedaStyle);

                total = total.add(t.valor());
            }

            Row totalRow = sheet.createRow(rowIdx + 1);
            org.apache.poi.ss.usermodel.Cell lblTotal = totalRow.createCell(5);
            lblTotal.setCellValue("TOTAL:");
            lblTotal.setCellStyle(totalLabelStyle);

            org.apache.poi.ss.usermodel.Cell valTotal = totalRow.createCell(6);
            valTotal.setCellValue(total.doubleValue());
            valTotal.setCellStyle(totalValorStyle);

            for (int i = 0; i < colunas.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    public byte[] gerarPdf(String anoMes, Integer cartaoId) {
        List<TransacaoResponse> transacoes = transacaoService.listar(anoMes, cartaoId, "MES");
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        com.lowagie.text.Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(15, 23, 42));
        com.lowagie.text.Font fontSub = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
        com.lowagie.text.Font fontHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
        com.lowagie.text.Font fontCorpo = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        com.lowagie.text.Font fontTotal = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(15, 23, 42));

        Paragraph titulo = new Paragraph("Relatório de Controle Financeiro", fontTitulo);
        titulo.setSpacingAfter(4);
        document.add(titulo);

        String periodo = (anoMes != null && !anoMes.isBlank()) ? "Período: " + anoMes : "Período: Todos os meses";
        Paragraph sub = new Paragraph(periodo + "  |  Transações: " + transacoes.size(), fontSub);
        sub.setSpacingAfter(14);
        document.add(sub);

        PdfPTable tabela = new PdfPTable(new float[]{2.2f, 3.2f, 2f, 2f, 1.8f});
        tabela.setWidthPercentage(100);

        String[] headers = {"Data/Hora", "Estabelecimento", "Cartão", "Categoria", "Valor"};
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, fontHeader));
            cell.setBackgroundColor(new Color(30, 41, 59));
            cell.setPadding(6);
            cell.setHorizontalAlignment(h.equals("Valor") ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            tabela.addCell(cell);
        }

        BigDecimal total = BigDecimal.ZERO;
        for (TransacaoResponse t : transacoes) {
            adicionarCelula(tabela, t.dataHora() != null ? t.dataHora().format(fmtData) : "-", fontCorpo, Element.ALIGN_LEFT);
            adicionarCelula(tabela, t.estabelecimento(), fontCorpo, Element.ALIGN_LEFT);
            adicionarCelula(tabela, t.cartaoNome(), fontCorpo, Element.ALIGN_LEFT);
            adicionarCelula(tabela, t.categoriaNome() != null ? t.categoriaNome() : "Sem categoria", fontCorpo, Element.ALIGN_LEFT);
            adicionarCelula(tabela, fmtMoeda.format(t.valor()), fontCorpo, Element.ALIGN_RIGHT);
            total = total.add(t.valor());
        }

        document.add(tabela);

        Paragraph pTotal = new Paragraph("Total no período: " + fmtMoeda.format(total), fontTotal);
        pTotal.setAlignment(Element.ALIGN_RIGHT);
        pTotal.setSpacingBefore(12);
        document.add(pTotal);

        document.close();
        return out.toByteArray();
    }

    private void adicionarCelula(PdfPTable tabela, String texto, com.lowagie.text.Font font, int alinhamento) {
        PdfPCell cell = new PdfPCell(new Phrase(texto, font));
        cell.setPadding(5);
        cell.setHorizontalAlignment(alinhamento);
        cell.setBorderColor(new Color(226, 232, 240));
        tabela.addCell(cell);
    }
}