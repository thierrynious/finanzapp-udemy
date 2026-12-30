package com.finanzmanager.finanzapp.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ParsedBankTransaction {

    private LocalDate date;
    private String bookingType;
    private String title;
    private String description;
    private double amount;
}