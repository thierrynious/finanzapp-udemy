package com.finanzmanager.finanzapp.service;

import com.finanzmanager.finanzapp.dto.BankStatementImportResult;
import com.finanzmanager.finanzapp.dto.CategoryReclassificationDTO;
import com.finanzmanager.finanzapp.dto.CategoryReclassificationResult;
import com.finanzmanager.finanzapp.dto.ParsedBankTransaction;
import com.finanzmanager.finanzapp.model.Category;
import com.finanzmanager.finanzapp.model.Transaction;
import com.finanzmanager.finanzapp.model.User;
import com.finanzmanager.finanzapp.repository.TransactionRepository;
import com.finanzmanager.finanzapp.service.security.CurrentUserService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class BankStatementUploadService {

    private final TransactionRepository transactionRepository;
    private final CurrentUserService currentUserService;
    private final CategoryService categoryService;
    private final PdfImportService pdfImportService;
    private final TransactionFingerprintService fingerprintService;

    public BankStatementUploadService(
            TransactionRepository transactionRepository,
            CurrentUserService currentUserService,
            CategoryService categoryService,
            PdfImportService pdfImportService,
            TransactionFingerprintService fingerprintService
    ) {
        this.transactionRepository = transactionRepository;
        this.currentUserService = currentUserService;
        this.categoryService = categoryService;
        this.pdfImportService = pdfImportService;
        this.fingerprintService = fingerprintService;
    }

    @Transactional
    public BankStatementImportResult importCsv(MultipartFile file) {
        User currentUser = currentUserService.getCurrentUser();

        int totalParsed = 0;
        int imported = 0;
        int duplicates = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            String headerLine = reader.readLine();

            if (headerLine == null || headerLine.isBlank()) {
                return new BankStatementImportResult(0, 0, 0);
            }

            headerLine = headerLine.replace("\"", "");
            String[] headers = headerLine.split(";");

            int dateIndex = findIndex(headers, "Buchungstag");
            int textIndex = findIndex(headers, "Buchungstext");
            int purposeIndex = findIndex(headers, "Verwendungszweck");
            int amountIndex = findIndex(headers, "Betrag");

            if (dateIndex == -1 || amountIndex == -1) {
                throw new IllegalArgumentException("Pflichtspalten nicht gefunden: Buchungstag oder Betrag.");
            }

            String line;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }

                line = line.replace("\"", "");
                String[] parts = line.split(";", -1);

                if (parts.length <= amountIndex || parts.length <= dateIndex) {
                    continue;
                }

                String dateRaw = parts[dateIndex].trim();
                String bookingText = textIndex >= 0 && textIndex < parts.length
                        ? parts[textIndex].trim()
                        : "";

                String purpose = purposeIndex >= 0 && purposeIndex < parts.length
                        ? parts[purposeIndex].trim()
                        : "";

                String amountRaw = parts[amountIndex].trim();

                if (dateRaw.isBlank() || amountRaw.isBlank()) {
                    continue;
                }

                totalParsed++;

                String normalizedAmount = amountRaw
                        .replace(".", "")
                        .replace(",", ".");

                double amount = Double.parseDouble(normalizedAmount);
                LocalDate parsedDate = parseDate(dateRaw);

                String resolvedTitle = !bookingText.isBlank() ? bookingText : purpose;

                if (resolvedTitle.isBlank()) {
                    resolvedTitle = "Importierte Transaktion";
                }

                final String title = resolvedTitle;
                final double finalAmount = amount;
                final LocalDate finalParsedDate = parsedDate;

                boolean exists = transactionRepository
                        .findFilteredByUser(
                                currentUser,
                                null,
                                null,
                                null,
                                org.springframework.data.domain.Pageable.unpaged()
                        )
                        .getContent()
                        .stream()
                        .anyMatch(tx ->
                                tx.getDate().equals(finalParsedDate)
                                        && tx.getTitle().equalsIgnoreCase(title)
                                        && Double.compare(tx.getAmount(), finalAmount) == 0
                        );

                if (exists) {
                    duplicates++;
                    continue;
                }

                String textForCategory = (purpose + " " + bookingText + " " + title).toLowerCase();

                Category category = categoryService.detectCategory(textForCategory, finalAmount);

                Transaction transaction = new Transaction();
                transaction.setTitle(title);
                transaction.setAmount(finalAmount);
                transaction.setDate(finalParsedDate);
                transaction.setUser(currentUser);
                transaction.setCategory(category);

                transactionRepository.save(transaction);
                imported++;
            }

        } catch (Exception e) {
            throw new RuntimeException("Fehler beim Verarbeiten der CSV: " + e.getMessage(), e);
        }

        return new BankStatementImportResult(totalParsed, imported, duplicates);
    }

    @Transactional
    public BankStatementImportResult importPdf(
            MultipartFile file,
            User currentUser
    ) {

        List<ParsedBankTransaction> parsedTransactions =
                pdfImportService.parsePdf(file);

        Map<String, Integer> occurrences = new HashMap<>();

        int totalParsed = parsedTransactions.size();
        int imported = 0;
        int duplicates = 0;

        for (ParsedBankTransaction parsed : parsedTransactions) {

            String fingerprint = createImportFingerprint(
                    parsed,
                    occurrences
            );

            boolean exists = transactionRepository
                    .existsByUserAndImportFingerprint(
                            currentUser,
                            fingerprint
                    );

            if (exists) {
                duplicates++;
                continue;
            }

            String title = parsed.getTitle();

            if (title == null || title.isBlank()) {
                title = "Importierte Transaktion";
            }

            String textForCategory = (
                    title + " "
                            + parsed.getDescription() + " "
                            + parsed.getBookingType()
            ).toLowerCase(Locale.ROOT);

            Category category = categoryService.detectCategory(
                    textForCategory,
                    parsed.getAmount(),
                    currentUser
            );

            Transaction transaction = new Transaction();

            transaction.setTitle(title);
            transaction.setAmount(parsed.getAmount());
            transaction.setDate(parsed.getDate());
            transaction.setUser(currentUser);
            transaction.setCategory(category);
            transaction.setImportFingerprint(fingerprint);

            transactionRepository.save(transaction);

            imported++;
        }

        return new BankStatementImportResult(
                totalParsed,
                imported,
                duplicates
        );
    }

    public List<CategoryReclassificationDTO> previewReclassification(
            MultipartFile file,
            User currentUser
    ) {
        List<ParsedBankTransaction> parsedTransactions =
                pdfImportService.parsePdf(file);

        Map<String, Integer> occurrences = new HashMap<>();

        List<CategoryReclassificationDTO> result = new ArrayList<>();

        for (ParsedBankTransaction parsed : parsedTransactions) {

            String fingerprint = createImportFingerprint(
                    parsed,
                    occurrences
            );

            Transaction transaction = transactionRepository
                    .findByUserAndImportFingerprint(
                            currentUser,
                            fingerprint
                    )
                    .orElse(null);

            if (transaction == null) {
                continue;
            }

            String textForCategory = (
                    parsed.getTitle() + " "
                            + parsed.getDescription() + " "
                            + parsed.getBookingType()
            ).toLowerCase(Locale.ROOT);

            String newCategory = categoryService.detectCategoryName(
                    textForCategory,
                    parsed.getAmount()
            );

            String oldCategory = transaction.getCategory() != null
                    ? transaction.getCategory().getName()
                    : null;

            boolean changed = !Objects.equals(
                    oldCategory,
                    newCategory
            );

            result.add(new CategoryReclassificationDTO(
                    transaction.getId(),
                    transaction.getDate(),
                    transaction.getTitle(),
                    transaction.getAmount(),
                    oldCategory,
                    newCategory,
                    changed
            ));
        }

        return result;
    }

    @Transactional
    public CategoryReclassificationResult applyReclassification(
            MultipartFile file,
            User currentUser
    ) {
        List<ParsedBankTransaction> parsedTransactions =
                pdfImportService.parsePdf(file);

        Map<String, Integer> occurrences = new HashMap<>();

        int totalParsed = parsedTransactions.size();
        int matched = 0;
        int updated = 0;
        int unchanged = 0;
        int notFound = 0;

        for (ParsedBankTransaction parsed : parsedTransactions) {

            String fingerprint = createImportFingerprint(
                    parsed,
                    occurrences
            );

            Transaction transaction = transactionRepository
                    .findByUserAndImportFingerprint(
                            currentUser,
                            fingerprint
                    )
                    .orElse(null);

            if (transaction == null) {
                notFound++;
                continue;
            }

            matched++;

            String textForCategory = (
                    parsed.getTitle() + " "
                            + parsed.getDescription() + " "
                            + parsed.getBookingType()
            ).toLowerCase(Locale.ROOT);

            Category newCategory = categoryService.detectCategory(
                    textForCategory,
                    parsed.getAmount(),
                    currentUser
            );

            Category oldCategory = transaction.getCategory();

            if (oldCategory != null
                    && oldCategory.getId().equals(newCategory.getId())) {

                unchanged++;
                continue;
            }

            transaction.setCategory(newCategory);

            transactionRepository.save(transaction);

            updated++;
        }

        return new CategoryReclassificationResult(
                totalParsed,
                matched,
                updated,
                unchanged,
                notFound
        );
    }

    private int findIndex(String[] headers, String target) {
        for (int i = 0; i < headers.length; i++) {
            if (headers[i].trim().equalsIgnoreCase(target)) {
                return i;
            }
        }

        return -1;
    }

    private LocalDate parseDate(String raw) {
        List<DateTimeFormatter> formatters = List.of(
                DateTimeFormatter.ofPattern("dd.MM.yyyy"),
                DateTimeFormatter.ofPattern("dd.MM.yy")
        );

        for (DateTimeFormatter formatter : formatters) {
            try {
                return LocalDate.parse(raw, formatter);
            } catch (Exception ignored) {
            }
        }

        throw new IllegalArgumentException("Ungültiges Datum: " + raw);
    }

    private String createImportFingerprint(
            ParsedBankTransaction transaction,
            Map<String, Integer> occurrences
    ) {

        String baseFingerprint =
                fingerprintService.generateFingerprint(
                        transaction, 0
                );

        int occurrence = occurrences.merge(
                baseFingerprint,
                1,
                Integer::sum
        );

        return fingerprintService.generateFingerprint(
                transaction,
                occurrence
        );
    }

}