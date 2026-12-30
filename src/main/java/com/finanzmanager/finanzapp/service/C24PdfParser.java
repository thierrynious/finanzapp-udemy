package com.finanzmanager.finanzapp.service;

import com.finanzmanager.finanzapp.dto.ParsedBankTransaction;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class C24PdfParser {

    private static final Pattern PERIOD_PATTERN =
            Pattern.compile(
                    "Kontoauszug\\s+(\\d{2})/(\\d{4})"
            );

    private static final Pattern TRANSACTION_PATTERN =
            Pattern.compile(
                    "^(\\d{2}\\.\\d{2}\\.)\\h+" +
                            "(\\d{2}\\.\\d{2}\\.)\\h+" +
                            "(.+?)\\h+" +
                            "([+-]?[\\d.]+,\\d{2})\\h*€\\h*$"
            );

    public List<ParsedBankTransaction> parse(String text) {

        List<ParsedBankTransaction> transactions =
                new ArrayList<>();

        YearMonth period = extractPeriod(text);

        ParsedBankTransaction current = null;

        boolean insideTransactions = false;

        for (String rawLine : text.split("\\R")) {

            String line = rawLine
                    .replace('\u00A0', ' ')
                    .replace('\u202F', ' ')
                    .replace('\u2212', '-')
                    .strip();

            if (line.isBlank()) {
                continue;
            }

            // Beginn der Transaktionstabelle
            if (line.startsWith("Buchung")
                    && line.contains("Valuta")
                    && line.contains("Betrag")) {

                insideTransactions = true;
                continue;
            }

            // Ende der Transaktionstabelle
            if (line.equals("C24 Bank GmbH")
                    || line.equals("Zusammenfassung")
                    || line.equals("Weitere Informationen")) {

                if (current != null) {
                    transactions.add(current);
                    current = null;
                }

                insideTransactions = false;
                continue;
            }

            if (!insideTransactions) {
                continue;
            }

            Matcher matcher =
                    TRANSACTION_PATTERN.matcher(line);
            if (line.matches("^\\d{2}\\.\\d{2}\\..*")) {
                System.out.println(
                        "Transaktionszeile erkannt: " + line
                );

                System.out.println(
                        "Regex Match: " + matcher.matches()
                );
            }

            if (matcher.matches()) {

                if (current != null) {
                    transactions.add(current);
                }

                LocalDate date = parseDate(
                        matcher.group(1),
                        period
                );

                String bookingType = matcher.group(3);

                double amount = parseAmount(
                        matcher.group(4)
                );

                current = new ParsedBankTransaction(
                        date,
                        bookingType,
                        "",
                        "",
                        amount
                );

                continue;
            }

            // Empfänger und Verwendungszweck
            if (current != null) {

                if (line.startsWith("IBAN:")
                        || line.startsWith("BIC:")) {
                    continue;
                }

                if (current.getTitle().isBlank()) {

                    current.setTitle(line);

                } else {

                    String description =
                            current.getDescription();

                    current.setDescription(
                            (description + " " + line).trim()
                    );
                }
            }
        }

        if (current != null) {
            transactions.add(current);
        }
        System.out.println(
                "Anzahl erkannter Transaktionen: "
                        + transactions.size()
        );
        return transactions;
    }

    private YearMonth extractPeriod(String text) {

        Matcher matcher = PERIOD_PATTERN.matcher(text);

        if (matcher.find()) {

            int month = Integer.parseInt(matcher.group(1));
            int year = Integer.parseInt(matcher.group(2));

            return YearMonth.of(year, month);
        }

        throw new IllegalArgumentException(
                "Kontoauszugszeitraum nicht gefunden."
        );
    }

    private LocalDate parseDate(
            String rawDate,
            YearMonth period
    ) {

        String[] parts = rawDate.split("\\.");

        int day = Integer.parseInt(parts[0]);
        int month = Integer.parseInt(parts[1]);

        int year = period.getYear();

        if (month > period.getMonthValue()) {
            year--;
        }

        return LocalDate.of(year, month, day);
    }

    private double parseAmount(String rawAmount) {

        return Double.parseDouble(
                rawAmount
                        .replace(".", "")
                        .replace(",", ".")
        );
    }
}