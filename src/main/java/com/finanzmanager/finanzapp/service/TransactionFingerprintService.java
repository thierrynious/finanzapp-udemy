package com.finanzmanager.finanzapp.service;

import com.finanzmanager.finanzapp.dto.ParsedBankTransaction;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class TransactionFingerprintService {

    public String generateFingerprint(
            ParsedBankTransaction transaction,
            int occurrence
    ) {

        String content = String.join("|",
                transaction.getDate().toString(),
                normalize(transaction.getBookingType()),
                normalize(transaction.getTitle()),
                normalize(transaction.getDescription()),
                BigDecimal.valueOf(transaction.getAmount())
                        .setScale(2, RoundingMode.HALF_UP)
                        .toPlainString(),
                String.valueOf(occurrence)
        );

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    content.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "Fingerprint konnte nicht generiert werden",
                    e
            );
        }
    }

    private String normalize(String value) {

        if (value == null) {
            return "";
        }

        return value
                .strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }
}