package com.finanzmanager.finanzapp.simulation;

public class SavingsPlanSimulation extends FinancialSimulation {

    private final double monthlyAmount;

    public SavingsPlanSimulation(double monthlyAmount, double interestRate, int years) {
        super(interestRate, years);
        this.monthlyAmount = monthlyAmount;
    }

    @Override
    public double calculate() {
        double capital = 0;
        double monthlyRate = interestRate / 100 / 12;

        for (int i = 0; i < years*12; i++) {
            capital+=capital*monthlyRate;
            capital+=monthlyAmount;
        }
        return capital;
    }
}
