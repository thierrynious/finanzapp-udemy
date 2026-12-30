package com.finanzmanager.finanzapp.simulation;

import java.util.List;

public class SimulationDemo {

    static void main(String[] args) {

        List<Simulatable> simulations = List.of(
                new FixedDepositSimulation(5000, 3, 5),
                new SavingsPlanSimulation(200, 3, 5)
        );

        for (Simulatable simulation : simulations) {
            System.out.printf("%s:%.2f EUR%n",
                    simulation.getClass().getSimpleName(),
                    simulation.calculate()
            );
        }
    }
}
