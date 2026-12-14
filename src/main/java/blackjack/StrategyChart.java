package blackjack;

import java.util.Set;

/**
 * Basic strategy for a given set of rules. Nothing here is a hard-coded table: every cell is
 * worked out by comparing the expected value of each play, so the chart changes with the number
 * of decks, S17/H17, DAS and surrender.
 *
 * <p>Upcards are 2..11 (11 is the ace). Tables are indexed {@code [total][upcard - 2]}.
 */
public final class StrategyChart {
    private static final double EPS = 1e-9;
    public static final String UPCARDS = "2  3  4  5  6  7  8  9  T  A";

    private final Rules rules;
    private final Play[][] hard = new Play[22][10];   // totals 4..21
    private final Play[][] soft = new Play[22][10];   // totals 12..21
    private final Play[][] pair = new Play[12][10];   // pair card value 2..11
    private final double[][][] hardEv = new double[22][10][];
    private final double[][][] softEv = new double[22][10][];
    private final double[][][] pairEv = new double[12][10][];

    private StrategyChart(Rules rules) {
        this.rules = rules;
    }

    public static StrategyChart generate(Rules rules) {
        StrategyChart chart = new StrategyChart(rules);
        for (int up = 2; up <= 11; up++) {
            int u = up - 2;
            for (int total = 4; total <= 21; total++) {
                chart.hardEv[total][u] = chart.hardEvs(total, up);
                chart.hard[total][u] = chart.choose(chart.hardEv[total][u]);
            }
            for (int total = 12; total <= 21; total++) {
                int other = total == 12 ? 11 : total - 11;
                EvCalculator ev = new EvCalculator(rules, up, 11, other);
                chart.softEv[total][u] = chart.evs(ev, total - 10, true, Double.NaN);
                chart.soft[total][u] = chart.choose(chart.softEv[total][u]);
            }
            for (int v = 2; v <= 11; v++) {
                EvCalculator ev = new EvCalculator(rules, up, v, v);
                boolean aces = v == 11;
                chart.pairEv[v][u] = chart.evs(ev, aces ? 2 : 2 * v, aces, ev.split(v));
                chart.pair[v][u] = chart.choose(chart.pairEv[v][u]);
            }
        }
        return chart;
    }

    /**
     * EVs for a hard total, averaged over every two-card way of making it (10+6 and 9+7 for
     * 16, and so on), weighted by how often each is dealt. Pairs are left to the pair table
     * unless they are the only way to make the total.
     */
    private double[] hardEvs(int total, int up) {
        double[] sum = new double[Action.values().length];
        double weightSum = 0;
        for (int a = 2; a <= 10; a++) {
            int b = total - a;
            if (b <= a || b > 10) continue;
            double w = cardsLeft(a, up) * cardsLeft(b, up);
            double[] e = evs(new EvCalculator(rules, up, a, b), total, false, Double.NaN);
            for (int i = 0; i < sum.length; i++) sum[i] += w * e[i];
            weightSum += w;
        }
        if (weightSum == 0) {
            int a = total >= 12 ? 10 : total / 2;
            return evs(new EvCalculator(rules, up, a, total - a), total, false, Double.NaN);
        }
        for (int i = 0; i < sum.length; i++) sum[i] /= weightSum;
        return sum;
    }

    private double cardsLeft(int value, int up) {
        return (value == 10 ? 16 : 4) * rules.decks() - (value == up ? 1 : 0);
    }

    /** EVs indexed by {@link Action#ordinal()}; NaN where the action does not apply. */
    private double[] evs(EvCalculator ev, int hardTotal, boolean ace, double split) {
        double[] e = new double[Action.values().length];
        e[Action.HIT.ordinal()] = ev.hit(hardTotal, ace);
        e[Action.STAND.ordinal()] = ev.stand(hardTotal, ace);
        e[Action.DOUBLE.ordinal()] = ev.doubleDown(hardTotal, ace);
        e[Action.SPLIT.ordinal()] = split;
        e[Action.SURRENDER.ordinal()] = rules.lateSurrender() ? -0.5 : Double.NaN;
        return e;
    }

    private Play choose(double[] e) {
        double hit = e[Action.HIT.ordinal()];
        double stand = e[Action.STAND.ordinal()];
        double dbl = e[Action.DOUBLE.ordinal()];
        double split = e[Action.SPLIT.ordinal()];
        double surrender = e[Action.SURRENDER.ordinal()];

        boolean hitBeatsStand = hit > stand + EPS;
        double best = Math.max(hit, stand);
        Play play = hitBeatsStand ? Play.H : Play.S;
        if (dbl > best + EPS) {
            play = hitBeatsStand ? Play.D : Play.DS;
            best = dbl;
        }
        boolean splitting = !Double.isNaN(split) && split > best + EPS;
        if (splitting) {
            play = Play.P;
            best = split;
        }
        if (!Double.isNaN(surrender) && surrender > best + EPS) {
            play = splitting ? Play.RP : hitBeatsStand ? Play.RH : Play.RS;
        }
        return play;
    }

    public Rules rules() {
        return rules;
    }

    /** The chart cell that applies to this hand. */
    public Play cell(Hand hand, int up, boolean canSplit) {
        int u = up - 2;
        if (hand.isPair()) {
            Play p = pair[hand.pairValue()][u];
            if (canSplit || !p.wantsSplit()) return p;
        }
        return hand.isSoft() ? soft[hand.total()][u] : hard[hand.total()][u];
    }

    /** Basic-strategy action for the hand, limited to what is legal right now. */
    public Action decide(Hand hand, int up, Set<Action> legal) {
        int u = up - 2;
        if (hand.isPair()) {
            Action a = pair[hand.pairValue()][u].resolve(legal);
            if (a != null) return a;
        }
        Play p = hand.isSoft() ? soft[hand.total()][u] : hard[hand.total()][u];
        Action a = p.resolve(legal);
        return a != null ? a : Action.STAND;
    }

    /**
     * Expected value of an action on a fresh two-card hand, in bets. NaN when it does not apply.
     * For hands of three or more cards this is only an approximation.
     */
    public double ev(Hand hand, int up, Action action) {
        int u = up - 2;
        double[] e = hand.isPair() ? pairEv[hand.pairValue()][u]
                : hand.isSoft() ? softEv[hand.total()][u] : hardEv[hand.total()][u];
        return e[action.ordinal()];
    }

    public Play hard(int total, int up) {
        return hard[total][up - 2];
    }

    public Play soft(int total, int up) {
        return soft[total][up - 2];
    }

    public Play pair(int value, int up) {
        return pair[value][up - 2];
    }

    private static String row(Play[] cells) {
        return row(cells, false);
    }

    private static String row(Play[] cells, boolean color) {
        StringBuilder sb = new StringBuilder();
        for (Play p : cells) {
            String cell = String.format("%-3s", p.code());
            sb.append(color ? ansi(p) + cell + "\u001B[0m" : cell);
        }
        return color ? sb.toString() : sb.toString().stripTrailing();
    }

    /** Background colours in the style of a casino strategy card. */
    private static String ansi(Play p) {
        return switch (p) {
            case H -> "\u001B[30;42m";       // green
            case S -> "\u001B[97;41m";       // red
            case D, DS -> "\u001B[30;43m";   // yellow
            case P -> "\u001B[97;44m";       // blue
            case RH, RS, RP -> "\u001B[30;47m"; // grey
        };
    }

    public String hardRow(int total) {
        return row(hard[total]);
    }

    public String softRow(int total) {
        return row(soft[total]);
    }

    public String pairRow(int value) {
        return row(pair[value]);
    }

    public String render() {
        return render(false);
    }

    /** The full chart as text, optionally with terminal colours. */
    public String render(boolean color) {
        StringBuilder sb = new StringBuilder();
        sb.append("Basic strategy: ").append(rules.describe()).append("\n\n");
        sb.append("HARD     ").append(UPCARDS).append('\n');
        for (int t = 5; t <= 17; t++) {
            String label = t == 5 ? "5-7" : t == 17 ? "17+" : String.valueOf(t);
            if (t == 6 || t == 7) continue;
            sb.append(String.format("%-9s%s%n", label, row(hard[t], color)));
        }
        sb.append("\nSOFT     ").append(UPCARDS).append('\n');
        for (int t = 13; t <= 20; t++) {
            sb.append(String.format("%-9s%s%n", "A," + (t - 11), row(soft[t], color)));
        }
        sb.append("\nPAIRS    ").append(UPCARDS).append('\n');
        for (int v = 2; v <= 11; v++) {
            String c = v == 11 ? "A" : v == 10 ? "T" : String.valueOf(v);
            sb.append(String.format("%-9s%s%n", c + "," + c, row(pair[v], color)));
        }
        sb.append("\nH hit   S stand   D double (else hit)   Ds double (else stand)   P split\n");
        sb.append("Rh surrender (else hit)   Rs surrender (else stand)   Rp surrender (else split)\n");
        return sb.toString();
    }
}
