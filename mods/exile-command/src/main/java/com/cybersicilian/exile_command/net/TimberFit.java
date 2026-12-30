package com.cybersicilian.exile_command.net;

/**
 * Fixed ReLU weights for ranking building materials. Inputs in order are missing fittings, log demand,
 * harvestable logs, stone demand and harvestable stone. Each gathering trip costs one per raw unit.
 * Uncovered demand costs three more. Only the inventory and construction ledger can pay for an order.
 */
final class TimberFit {
    private TimberFit() {}
    // Hidden units keep each resource in its own column. A good quarry cannot cover a missing roof beam.
    private static final int[][] W = {
            {1, 0,  0, 0,  0},
            {0, 1, -1, 0,  0},
            {0, 1,  0, 0,  0},
            {0, 0,  0, 1, -1},
            {0, 0,  0, 1,  0}};
    private static final int[] OUT = {4, 3, 1, 3, 1};

    static long cost(int shortage, int wood, int stand) { return cost(shortage, wood, stand, 0, 0); }

    static long cost(int shortage, int wood, int stand, int stone, int pit) {
        int[] inputs = {shortage, wood, stand, stone, pit};
        long score = 0;
        for (int i = 0; i < W.length; i++) {
            long value = 0;
            for (int j = 0; j < inputs.length; j++) value += (long) W[i][j] * Math.max(0, inputs[j]);
            score += OUT[i] * Math.max(0L, value);
        }
        return score;
    }
}
