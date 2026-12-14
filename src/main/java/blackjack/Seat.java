package blackjack;

import java.util.ArrayList;
import java.util.List;

/** One player position at the table, with running results. All money is in betting units. */
public final class Seat {
    private final String name;
    private final PlayerStrategy strategy;
    final List<Hand> hands = new ArrayList<>();
    double insurance;
    double roundNet;

    private long rounds;
    private long handsPlayed;
    private double initialWagered;
    private double net;
    private double sumSquares;

    Seat(String name, PlayerStrategy strategy) {
        this.name = name;
        this.strategy = strategy;
    }

    void record(double initialBet) {
        rounds++;
        handsPlayed += hands.size();
        initialWagered += initialBet;
        net += roundNet;
        sumSquares += roundNet * roundNet;
    }

    public String name() {
        return name;
    }

    public PlayerStrategy strategy() {
        return strategy;
    }

    /** Hands from the current or most recent round. */
    public List<Hand> hands() {
        return List.copyOf(hands);
    }

    /** Win or loss on the most recent round. */
    public double lastRoundNet() {
        return roundNet;
    }

    public long rounds() {
        return rounds;
    }

    public long handsPlayed() {
        return handsPlayed;
    }

    public double net() {
        return net;
    }

    public double averageBet() {
        return rounds == 0 ? 0 : initialWagered / rounds;
    }

    /** Player's edge: net result as a fraction of the money put out as opening bets. */
    public double edge() {
        return initialWagered == 0 ? 0 : net / initialWagered;
    }

    /** Average result per round, in units. */
    public double evPerRound() {
        return rounds == 0 ? 0 : net / rounds;
    }

    /** Variance of the result of one round, in units squared. */
    public double variancePerRound() {
        if (rounds == 0) return 0;
        double mean = net / rounds;
        return sumSquares / rounds - mean * mean;
    }
}
