package com.finanzmanager.finanzapp.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@AllArgsConstructor
public class CategoryReclassificationDTO {

    private Long transactionId;
    private LocalDate date;
    private String title;
    private double amount;
    private String oldCategory;
    private String newCategory;
    private boolean changed;
}