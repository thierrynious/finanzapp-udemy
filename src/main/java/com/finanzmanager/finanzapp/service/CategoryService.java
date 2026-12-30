package com.finanzmanager.finanzapp.service;

import com.finanzmanager.finanzapp.exception.CategoryNotFoundException;
import com.finanzmanager.finanzapp.model.Category;
import com.finanzmanager.finanzapp.model.CategoryType;
import com.finanzmanager.finanzapp.model.User;
import com.finanzmanager.finanzapp.repository.CategoryRepository;
import com.finanzmanager.finanzapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Comparator;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private static final List<CategoryRule> RULES = List.of(

            new CategoryRule("Bargeld", CategoryType.AUSGABE, List.of(
                    "bargeldauszahlung",
                    "bargeldabhebung",
                    "geldautomat",
                    "atm"
            ), 300),

            new CategoryRule("Lebensmittel", CategoryType.AUSGABE, List.of(
                    "rewe", "aldi", "lidl", "edeka", "netto",
                    "penny", "kaufland", "supermarkt"
            ), 200),

            new CategoryRule("Shopping", CategoryType.AUSGABE, List.of(
                    "amazon", "amzn", "zalando", "ebay", "klarna"
            ), 200),

            new CategoryRule("Miete", CategoryType.AUSGABE, List.of(
                    "miete", "rent", "wohnung", "vermieter"
            ), 200),

            new CategoryRule("Transport", CategoryType.AUSGABE, List.of(
                    "deutsche bahn", "db ", "uber", "bolt",
                    "tankstelle", "shell", "aral", "esso",
                    "oil 267", "oil!", "jet tankstelle"
            ), 200),

            new CategoryRule("Telefon & Internet", CategoryType.AUSGABE, List.of(
                    "vodafone", "telekom", "freenet", "o2",
                    "telefon", "internet", "handy"
            ), 200),

            new CategoryRule("Nebenkosten", CategoryType.AUSGABE, List.of(
                    "strom", "gas", "energie", "wasser", "stadtwerke"
            ), 200),

            new CategoryRule("Versicherung", CategoryType.AUSGABE, List.of(
                    "versicherung", "huk", "allianz", "axa"
            ), 200),

            new CategoryRule("Abos & Unterhaltung", CategoryType.AUSGABE, List.of(
                    "netflix", "spotify", "disney", "apple",
                    "google", "prime video", "youtube", "deezer"
            ), 220),

            new CategoryRule("Gesundheit", CategoryType.AUSGABE, List.of(
                    "apotheke", "arztpraxis", "krankenhaus",
                    "zahnarzt", "physiotherapie"
            ), 200),

            new CategoryRule("Drogerie", CategoryType.AUSGABE, List.of(
                    "dm-drogerie", "rossmann", "mueller drogerie"
            ), 200),

            new CategoryRule("Freizeit", CategoryType.AUSGABE, List.of(
                    "kino", "restaurant", "cafe", "café",
                    "mcdonald", "burger king", "amrest"
            ), 200),

            new CategoryRule("Finanzen", CategoryType.AUSGABE, List.of(
                    "kreditkarte",
                    "kreditkartenabrechnung",
                    "kreditrate",
                    "bankgebühr",
                    "entgeltabschluss"
            ), 200),

            new CategoryRule("Transfers", CategoryType.AUSGABE, List.of(
                    "überweisung", "ueberweisung",
                    "taptap", "remitly", "western union",
                    "moneygram"
            ), 100),

            new CategoryRule("Fixkosten", CategoryType.AUSGABE, List.of(
                    "lastschrift", "folgelastschrift", "sepa"
            ), 50),

            new CategoryRule("Alltag", CategoryType.AUSGABE, List.of(
                    "kartenzahlung"
            ), 10),

            new CategoryRule("Einkommen", CategoryType.EINNAHME, List.of(
                    "gehalt", "lohn", "salary",
                    "echtzeit-gutschrift", "gutschrift"
            ), 200)
    );

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Benutzer nicht gefunden"));
    }

    public Category createCategory(Category category) {
        User user = getCurrentUser();

        boolean exists = categoryRepository.existsByUserAndNameIgnoreCaseAndType(
                user,
                category.getName(),
                category.getType()
        );

        if (exists) {
            throw new RuntimeException("Diese Kategorie existiert bereits");
        }

        category.setUser(user);
        return categoryRepository.save(category);
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findByUser(getCurrentUser());
    }

    public Category getCategoryById(Long id) {
        User user = getCurrentUser();

        return categoryRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new CategoryNotFoundException(id));
    }

    public List<Category> getByType(CategoryType type) {
        return categoryRepository.findByUserAndType(getCurrentUser(), type);
    }

    public List<Category> searchByName(String keyword) {
        return categoryRepository.findByUserAndNameContainingIgnoreCase(getCurrentUser(), keyword);
    }

    public Category updateCategory(Long id, Category updatedCategory) {
        Category existingCategory = getCategoryById(id);

        existingCategory.setName(updatedCategory.getName());
        existingCategory.setType(updatedCategory.getType());

        return categoryRepository.save(existingCategory);
    }

    public void deleteCategory(Long id) {
        Category category = getCategoryById(id);
        categoryRepository.delete(category);
    }

    public String detectCategoryName(
            String textForCategory,
            double amount
    ) {
        String text = textForCategory == null
                ? ""
                : textForCategory.toLowerCase(Locale.ROOT);

        return RULES.stream()
                .filter(rule -> rule.matches(text, amount))
                .sorted(
                        Comparator.comparingInt(
                                CategoryRule::getPriority
                        ).reversed()
                )
                .map(CategoryRule::getCategoryName)
                .findFirst()
                .orElse(amount >= 0
                        ? "Einkommen"
                        : "Sonstiges");
    }

    public Category detectCategory(String textForCategory, double amount) {
        return detectCategory(textForCategory, amount, getCurrentUser());
    }

    public Category detectCategory(
            String textForCategory,
            double amount,
            User user
    ) {
        CategoryType type = amount >= 0
                ? CategoryType.EINNAHME
                : CategoryType.AUSGABE;

        String categoryName = detectCategoryName(
                textForCategory,
                amount
        );

        return categoryRepository
                .findByUserAndNameIgnoreCaseAndType(
                        user,
                        categoryName,
                        type
                )
                .orElseGet(() -> {
                    Category category = new Category();

                    category.setName(categoryName);
                    category.setType(type);
                    category.setUser(user);

                    return categoryRepository.save(category);
                });
    }
}