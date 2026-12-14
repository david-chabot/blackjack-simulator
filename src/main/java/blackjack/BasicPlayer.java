package blackjack;

import java.util.Set;

/** Flat-bets one unit and plays perfect basic strategy. */
public final class BasicPlayer implements PlayerStrategy {
    private final StrategyChart chart;

    public BasicPlayer(StrategyChart chart) {
        this.chart = chart;
    }

    @Override
    public double bet(Table table) {
        return 1;
    }

    @Override
    public Action decide(Table table, Hand hand, Set<Action> legal) {
        return chart.decide(hand, table.upcardValue(), legal);
    }
}
