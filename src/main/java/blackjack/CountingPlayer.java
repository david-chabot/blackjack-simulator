package blackjack;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Hi-Lo card counter: raises the bet with the true count, takes insurance at +3, and departs
 * from basic strategy using the "Illustrious 18" and "Fab 4" index plays.
 *
 * <p>The index numbers are the standard published ones for multi-deck games.
 */
public final class CountingPlayer implements PlayerStrategy {

    /** A count-based departure from basic strategy on a hard total. */
    public record IndexPlay(int total, int up, int index, boolean atOrAbove, Action action) {
        boolean triggered(int trueCount) {
            return atOrAbove ? trueCount >= index : trueCount < index;
        }

        public String describe() {
            String u = up == 11 ? "A" : up == 10 ? "T" : String.valueOf(up);
            String when = atOrAbove ? "at " + signed(index) + " or higher" : "below " + signed(index);
            return String.format("%-9s %-9s %s", total + " vs " + u, action, when);
        }
    }

    public static final int INSURANCE_INDEX = 3;
    public static final int SPLIT_TENS_VS_5 = 5;
    public static final int SPLIT_TENS_VS_6 = 4;

    private final StrategyChart chart;
    private final int spread;
    private final List<IndexPlay> surrenders;
    private final List<IndexPlay> plays;

    /** @param spread biggest bet in units; the smallest is always 1 */
    public CountingPlayer(StrategyChart chart, int spread) {
        this.chart = chart;
        this.spread = Math.max(1, spread);
        boolean h17 = chart.rules().dealerHitsSoft17();
        this.surrenders = List.of(
                new IndexPlay(15, 10, 0, true, Action.SURRENDER),
                new IndexPlay(14, 10, 3, true, Action.SURRENDER),
                new IndexPlay(15, 9, 2, true, Action.SURRENDER),
                new IndexPlay(15, 11, h17 ? -1 : 1, true, Action.SURRENDER));
        this.plays = List.of(
                new IndexPlay(16, 10, 0, true, Action.STAND),
                new IndexPlay(15, 10, 4, true, Action.STAND),
                new IndexPlay(10, 10, 4, true, Action.DOUBLE),
                new IndexPlay(12, 3, 2, true, Action.STAND),
                new IndexPlay(12, 2, 3, true, Action.STAND),
                new IndexPlay(11, 11, 1, true, Action.DOUBLE),
                new IndexPlay(9, 2, 1, true, Action.DOUBLE),
                new IndexPlay(10, 11, h17 ? 3 : 4, true, Action.DOUBLE),
                new IndexPlay(9, 7, 3, true, Action.DOUBLE),
                new IndexPlay(16, 9, 5, true, Action.STAND),
                new IndexPlay(13, 2, -1, false, Action.HIT),
                new IndexPlay(12, 4, 0, false, Action.HIT),
                new IndexPlay(12, 5, -2, false, Action.HIT),
                new IndexPlay(12, 6, -1, false, Action.HIT),
                new IndexPlay(13, 3, -2, false, Action.HIT));
    }

    public List<IndexPlay> surrenderIndexes() {
        return surrenders;
    }

    public List<IndexPlay> playIndexes() {
        return plays;
    }

    /** Bet ramp: 1 unit at a true count of 0 or less, doubling per point up to the spread. */
    public int betFor(int trueCount) {
        if (trueCount <= 0) return 1;
        return Math.min(spread, 1 << Math.min(trueCount, 10));
    }

    @Override
    public double bet(Table table) {
        return betFor(table.trueCountFloor());
    }

    @Override
    public boolean takeInsurance(Table table, Hand hand) {
        return table.trueCountFloor() >= INSURANCE_INDEX;
    }

    @Override
    public Action decide(Table table, Hand hand, Set<Action> legal) {
        return decide(hand, table.upcardValue(), legal, table.trueCountFloor());
    }

    public Action decide(Hand hand, int up, Set<Action> legal, int tc) {
        Action basic = chart.decide(hand, up, legal);
        if (hand.isSoft()) return basic;
        int total = hand.total();

        if (legal.contains(Action.SPLIT) && hand.isPair() && hand.pairValue() == 10) {
            if ((up == 5 && tc >= SPLIT_TENS_VS_5) || (up == 6 && tc >= SPLIT_TENS_VS_6)) {
                return Action.SPLIT;
            }
        }
        if (basic == Action.SPLIT) return basic;

        if (legal.contains(Action.SURRENDER)) {
            for (IndexPlay s : surrenders) {
                if (s.total() == total && s.up() == up) {
                    if (s.triggered(tc)) return Action.SURRENDER;
                    Set<Action> rest = EnumSet.copyOf(legal);
                    rest.remove(Action.SURRENDER);
                    return decide(hand, up, rest, tc);
                }
            }
            if (basic == Action.SURRENDER) return basic;
        }

        for (IndexPlay d : plays) {
            if (d.total() == total && d.up() == up && d.triggered(tc) && legal.contains(d.action())) {
                return d.action();
            }
        }
        return basic;
    }

    static String signed(int n) {
        return n > 0 ? "+" + n : String.valueOf(n);
    }

    /** The index plays as text, for the chart command. */
    public String render() {
        StringBuilder sb = new StringBuilder();
        sb.append("Hi-Lo count plays (true count = running count / decks left)\n\n");
        sb.append("Tags: 2-6 = +1    7-9 = 0    10,J,Q,K,A = -1\n\n");
        sb.append("Bet ramp (units):  ");
        for (int tc = 0; tc <= 5; tc++) {
            sb.append(tc == 0 ? "TC<=0: " : "TC " + signed(tc) + ": ").append(betFor(tc)).append("   ");
        }
        sb.append("\n\nInsurance           TAKE      at ").append(signed(INSURANCE_INDEX)).append(" or higher\n");
        for (IndexPlay d : plays) sb.append(d.describe()).append('\n');
        sb.append(String.format("%-9s %-9s at %s or higher%n", "T,T vs 5", "SPLIT", signed(SPLIT_TENS_VS_5)));
        sb.append(String.format("%-9s %-9s at %s or higher%n", "T,T vs 6", "SPLIT", signed(SPLIT_TENS_VS_6)));
        if (chart.rules().lateSurrender()) {
            sb.append('\n');
            for (IndexPlay s : surrenders) sb.append(s.describe()).append('\n');
        }
        return sb.toString();
    }
}
