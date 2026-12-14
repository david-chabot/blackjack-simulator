package blackjack;

import java.util.Random;

/** Plays a large number of rounds with bot players and reports how each seat did. */
public final class Simulator {
    private Simulator() {
    }

    /** A table with the given number of counters (seated first) and basic-strategy players. */
    public static Table buildTable(Rules rules, int basicPlayers, int counters, int spread, long seed) {
        Table table = new Table(rules, new Random(seed));
        StrategyChart chart = StrategyChart.generate(rules);
        for (int i = 1; i <= counters; i++) {
            table.addSeat("Counter " + i, new CountingPlayer(chart, spread));
        }
        for (int i = 1; i <= basicPlayers; i++) {
            table.addSeat("Basic " + i, new BasicPlayer(chart));
        }
        return table;
    }

    public static void run(Table table, long rounds) {
        for (long i = 0; i < rounds; i++) table.playRound();
    }

    /** Rough rounds dealt per hour at a table with this many players. */
    public static int roundsPerHour(int players) {
        int[] speed = {0, 200, 140, 105, 85, 70, 60, 52};
        return speed[Math.max(1, Math.min(players, 7))];
    }

    /**
     * Bankroll, in units, at which the lifetime chance of going broke equals {@code risk},
     * for a game with a positive edge.
     */
    public static double bankrollForRisk(Seat seat, double risk) {
        return seat.variancePerRound() / (2 * seat.evPerRound()) * Math.log(1 / risk);
    }

    public static String report(Table table, double unit) {
        int perHour = roundsPerHour(table.seats().size());
        StringBuilder sb = new StringBuilder();
        sb.append(table.rules().describe()).append('\n');
        int n = table.seats().size();
        sb.append(String.format("%d %s, about %d rounds an hour, $%.0f betting unit%n%n",
                n, n == 1 ? "player" : "players", perHour, unit));
        sb.append(String.format("%-11s %11s %8s %9s %11s %11s%n",
                "Seat", "Rounds", "Avg bet", "Edge", "Win/hour", "Swing/hour"));
        for (Seat s : table.seats()) {
            sb.append(String.format("%-11s %,11d %8.2f %+8.2f%% %+11.2f %11.2f%n",
                    s.name(), s.rounds(), s.averageBet(), s.edge() * 100,
                    s.evPerRound() * perHour * unit,
                    Math.sqrt(s.variancePerRound() * perHour) * unit));
        }
        sb.append("\nEdge is the net result divided by the opening bets. Swing/hour is one\n");
        sb.append("standard deviation of an hour's result.\n");
        for (Seat s : table.seats()) {
            if (s.evPerRound() <= 0 || !(s.strategy() instanceof CountingPlayer)) continue;
            sb.append(String.format(
                    "%n%s: bankroll for a 5%% risk of ruin is about $%,.0f (%.0f units); for 1%%, $%,.0f.%n",
                    s.name(), bankrollForRisk(s, 0.05) * unit, bankrollForRisk(s, 0.05),
                    bankrollForRisk(s, 0.01) * unit));
        }
        return sb.toString();
    }
}
