package com.finanzmanager.finanzapp.simulation;

public abstract class FinancialSimulation implements Simulatable {
    protected final double interestRate;
    protected final int years;

    public FinancialSimulation(double interestRate, int years) {
        this.interestRate = interestRate;
        this.years = years;
    }

    @Override
    public abstract double calculate();
}
