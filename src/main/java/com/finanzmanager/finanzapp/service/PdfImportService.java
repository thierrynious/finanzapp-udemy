package com.finanzmanager.finanzapp.service;

import com.finanzmanager.finanzapp.dto.ParsedBankTransaction;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
public class PdfImportService {

    private final C24PdfParser c24PdfParser;

    public PdfImportService(C24PdfParser c24PdfParser) {
        this.c24PdfParser = c24PdfParser;
    }

    public String extractText(MultipartFile file) {

        try (PDDocument document =
                     Loader.loadPDF(file.getBytes())) {

            PDFTextStripper stripper =
                    new PDFTextStripper();

            stripper.setSortByPosition(true);

            return stripper.getText(document);

        } catch (IOException e) {

            throw new RuntimeException(
                    "Fehler beim Lesen der PDF-Datei", e
            );
        }
    }

    public List<ParsedBankTransaction> parsePdf(
            MultipartFile file
    ) {

        String text = extractText(file);

        return c24PdfParser.parse(text);
    }
}