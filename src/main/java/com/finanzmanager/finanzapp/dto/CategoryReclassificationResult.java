package com.finanzmanager.finanzapp.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CategoryReclassificationResult {

    private final int totalParsed;
    private final int matched;
    private final int updated;
    private final int unchanged;
    private final int notFound;
}