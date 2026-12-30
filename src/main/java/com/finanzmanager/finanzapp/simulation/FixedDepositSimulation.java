package com.finanzmanager.finanzapp.simulation;

public class FixedDepositSimulation extends FinancialSimulation {

    private final double initialAmount;

    public FixedDepositSimulation(double initialAmount, double interestRate, int years) {
        super(interestRate, years);
        this.initialAmount = initialAmount;
    }

    @Override
    public double calculate() {
        return initialAmount * Math.pow(1 + interestRate / 100, years);
    }
}
