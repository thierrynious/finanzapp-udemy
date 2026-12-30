package com.finanzmanager.finanzapp.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(basePackages = "com.finanzmanager.finanzapp.controller")
public class GlobalExceptionHandler {

    @ExceptionHandler({
            BankAccountNotFoundException.class,
            CategoryNotFoundException.class,
            TransactionNotFoundException.class
    })
    public ProblemDetail handleNotFound(RuntimeException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problem.setTitle("Ressource nicht gefunden");
        problem.setDetail(ex.getMessage());

        return problem;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(
            DataIntegrityViolationException ex
    ) {
        ProblemDetail problem =
                ProblemDetail.forStatus(HttpStatus.CONFLICT);

        problem.setTitle("Kategorie kann nicht gelöscht werden");
        problem.setDetail(
                "Die Kategorie kann nicht gelöscht werden, weil sie noch von Transaktionen oder Budgets verwendet wird."
        );

        return problem;
    }
}