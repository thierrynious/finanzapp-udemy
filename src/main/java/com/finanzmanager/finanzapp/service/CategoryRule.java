package com.finanzmanager.finanzapp.service;

import com.finanzmanager.finanzapp.model.CategoryType;

import java.util.List;
import java.util.Locale;

public class CategoryRule {

    private final String categoryName;
    private final CategoryType type;
    private final List<String> keywords;
    private final int priority;

    public CategoryRule(
            String categoryName,
            CategoryType type,
            List<String> keywords
    ) {
        this(categoryName, type, keywords, 100);
    }

    public CategoryRule(
            String categoryName,
            CategoryType type,
            List<String> keywords,
            int priority
    ) {
        this.categoryName = categoryName;
        this.type = type;
        this.keywords = List.copyOf(keywords);
        this.priority = priority;
    }

    public boolean matches(String text, double amount) {

        if (type == CategoryType.EINNAHME && amount < 0) {
            return false;
        }

        if (type == CategoryType.AUSGABE && amount >= 0) {
            return false;
        }

        if (text == null || text.isBlank()) {
            return false;
        }

        String normalizedText =
                text.toLowerCase(Locale.ROOT);

        return keywords.stream()
                .filter(keyword -> !keyword.isBlank())
                .anyMatch(keyword ->
                        normalizedText.contains(
                                keyword.toLowerCase(Locale.ROOT)
                        )
                );
    }

    public String getCategoryName() {
        return categoryName;
    }

    public CategoryType getType() {
        return type;
    }

    public int getPriority() {
        return priority;
    }
}