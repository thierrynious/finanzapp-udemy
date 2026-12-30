package com.finanzmanager.finanzapp.controller;

import com.finanzmanager.finanzapp.dto.BankStatementImportResult;
import com.finanzmanager.finanzapp.dto.CategoryReclassificationDTO;
import com.finanzmanager.finanzapp.dto.ParsedBankTransaction;
import com.finanzmanager.finanzapp.model.User;
import com.finanzmanager.finanzapp.repository.UserRepository;
import com.finanzmanager.finanzapp.service.BankStatementUploadService;
import com.finanzmanager.finanzapp.service.PdfImportService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.finanzmanager.finanzapp.dto.CategoryReclassificationResult;
import com.finanzmanager.finanzapp.service.security.CurrentUserService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/upload")
public class BankStatementUploadController {

    private final BankStatementUploadService uploadService;
    private final PdfImportService pdfImportService;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    public BankStatementUploadController(
            BankStatementUploadService uploadService,
            PdfImportService pdfImportService,
            UserRepository userRepository,
            CurrentUserService currentUserService
    ) {
        this.uploadService = uploadService;
        this.pdfImportService = pdfImportService;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/bankstatement")
    public ResponseEntity<Map<String, Object>> uploadBankStatement(
            @RequestParam("file") MultipartFile file
    ) {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Datei ist leer"
            ));
        }

        BankStatementImportResult result = uploadService.importCsv(file);

        return ResponseEntity.ok(Map.of(
                "totalParsed", result.getTotalParsed(),
                "imported", result.getImported(),
                "duplicates", result.getDuplicates(),
                "fileName", file.getOriginalFilename()
        ));
    }

    @PostMapping("/pdf/test")
    public ResponseEntity<String> testPdf(
            @RequestParam("file") MultipartFile file
    ) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("Datei ist leer");
        }
        String text = pdfImportService.extractText(file);
        return ResponseEntity.ok(text);
    }

    @PostMapping("/pdf/parse")
    public ResponseEntity<List<ParsedBankTransaction>> parsePdf(
            @RequestParam("file") MultipartFile file
    ) {

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        List<ParsedBankTransaction> transactions =
                pdfImportService.parsePdf(file);

        return ResponseEntity.ok(transactions);
    }

    @PostMapping("/pdf/import")
    public ResponseEntity<Map<String, Object>> importPdf(
            @RequestParam("file") MultipartFile file
    ) {

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", "Datei ist leer"
            ));
        }

        // TODO: Nur für lokale Entwicklung.
        User currentUser = currentUserService.getCurrentUser();

        BankStatementImportResult result =
                uploadService.importPdf(file, currentUser);

        return ResponseEntity.ok(Map.of(
                "totalParsed", result.getTotalParsed(),
                "imported", result.getImported(),
                "duplicates", result.getDuplicates(),
                "fileName", file.getOriginalFilename()
        ));
    }

    @PostMapping("/pdf/reclassify/preview")
    public ResponseEntity<List<CategoryReclassificationDTO>>
    previewReclassification(
            @RequestParam("file") MultipartFile file
    ) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        // TODO: Nur für lokale Entwicklung.
        // Später durch CurrentUserService ersetzen.
        User currentUser = userRepository
                .findByEmail("admin@test.de")
                .orElseThrow(() -> new IllegalStateException(
                        "Testbenutzer nicht gefunden"
                ));

        return ResponseEntity.ok(
                uploadService.previewReclassification(
                        file,
                        currentUser
                )
        );
    }

    @PostMapping("/pdf/reclassify/apply")
    public ResponseEntity<CategoryReclassificationResult>
    applyReclassification(
            @RequestParam("file") MultipartFile file
    ) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        User currentUser = userRepository
                .findByEmail("admin@test.de")
                .orElseThrow(() -> new IllegalStateException(
                        "Testbenutzer nicht gefunden"
                ));

        CategoryReclassificationResult result =
                uploadService.applyReclassification(
                        file,
                        currentUser
                );

        return ResponseEntity.ok(result);
    }
}