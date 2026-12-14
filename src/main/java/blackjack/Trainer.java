package blackjack;

import java.io.PrintStream;
import java.util.Scanner;
import java.util.Set;

/**
 * Interactive trainer: you play a seat from the keyboard and every decision is checked against
 * the strategy chart and the count.
 */
public final class Trainer implements PlayerStrategy {
    private final Scanner in;
    private final PrintStream out;
    private final StrategyChart chart;
    private final CountingPlayer coach;
    private Seat me;
    private double nextBet = 1;
    private boolean quit;
    private int decisions;
    private int correct;

    public Trainer(Scanner in, PrintStream out, StrategyChart chart) {
        this.in = in;
        this.out = out;
        this.chart = chart;
        this.coach = new CountingPlayer(chart, 12);
    }

    /** Runs the trainer until the player quits. */
    public void run(Table table, Seat mySeat) {
        this.me = mySeat;
        out.println("Blackjack trainer: " + table.rules().describe());
        out.println("Keys: h hit, s stand, d double, p split, r surrender, c check the count, q quit\n");
        int round = 0;
        while (askBet(table, ++round)) {
            table.playRound();
            showResult(table);
        }
        out.printf("%nYou played %d rounds and finished %+.1f units.%n", me.rounds(), me.net());
        if (decisions > 0) {
            out.printf("Decisions matching the chart: %d of %d (%.0f%%).%n",
                    correct, decisions, 100.0 * correct / decisions);
        }
    }

    private String readLine() {
        if (quit || !in.hasNextLine()) {
            quit = true;
            return null;
        }
        return in.nextLine().trim().toLowerCase();
    }

    private boolean askBet(Table table, int round) {
        out.printf("--- Round %d   bankroll %+.1f units ---%n", round, me.net());
        if (table.shuffleDue()) out.println("Cut card is out: shuffling, count resets to 0.");
        while (true) {
            out.print("Bet in units [1]: ");
            String line = readLine();
            if (line == null || line.equals("q")) return false;
            if (line.equals("c")) {
                countCheck(table);
                continue;
            }
            if (line.isEmpty()) {
                nextBet = 1;
                return true;
            }
            try {
                nextBet = Math.max(1, Integer.parseInt(line));
                return true;
            } catch (NumberFormatException e) {
                out.println("Enter a number, c or q.");
            }
        }
    }

    private void countCheck(Table table) {
        // A shuffle is about to happen, so the count the player should be holding is 0.
        int running = table.shuffleDue() ? 0 : table.runningCount();
        out.print("What is the running count? ");
        String line = readLine();
        if (line == null) return;
        String verdict;
        try {
            verdict = Integer.parseInt(line.replace("+", "")) == running ? "Correct." : "Not quite.";
        } catch (NumberFormatException e) {
            verdict = "";
        }
        out.printf("%s Running count %+d, %.1f decks left, true count %+.1f. A counter would bet %d.%n",
                verdict, running, table.decksRemaining(),
                table.shuffleDue() ? 0.0 : table.trueCount(),
                coach.betFor(table.shuffleDue() ? 0 : table.trueCountFloor()));
    }

    @Override
    public double bet(Table table) {
        return nextBet;
    }

    @Override
    public boolean takeInsurance(Table table, Hand hand) {
        showTable(table, hand);
        boolean right = table.trueCountFloor() >= CountingPlayer.INSURANCE_INDEX;
        out.print("Dealer shows an ace. Insurance? [y/N]: ");
        String line = readLine();
        if (line == null) return false;
        boolean take = line.startsWith("y");
        grade(take == right, right
                ? "Take it: the true count is +3 or higher."
                : "Decline: insurance only pays at a true count of +3 or higher.");
        return take;
    }

    @Override
    public Action decide(Table table, Hand hand, Set<Action> legal) {
        int up = table.upcardValue();
        Action basic = chart.decide(hand, up, legal);
        int tc = table.trueCountFloor();
        Action counted = coach.decide(hand, up, legal, tc);

        showTable(table, hand);
        Action choice = null;
        while (choice == null) {
            out.print(prompt(legal));
            String line = readLine();
            if (line == null) return basic;
            if (line.equals("c")) {
                out.printf("Running count %+d, true count %+.1f.%n", table.runningCount(), table.trueCount());
                continue;
            }
            if (line.equals("q")) {
                quit = true;
                return basic;
            }
            choice = parse(line);
            if (choice == null || !legal.contains(choice)) {
                out.println("Not available on this hand.");
                choice = null;
            }
        }

        String note = "Chart says " + basic + evNote(hand, up, basic, choice) + ".";
        if (counted != basic) {
            note += " Count play at a true count of " + CountingPlayer.signed(tc) + ": " + counted + ".";
        }
        grade(choice == basic || choice == counted, note);
        return choice;
    }

    private String evNote(Hand hand, int up, Action best, Action chosen) {
        if (hand.size() != 2 || best == chosen) return "";
        double b = chart.ev(hand, up, best);
        double c = chart.ev(hand, up, chosen);
        if (Double.isNaN(b) || Double.isNaN(c)) return "";
        return String.format(" (worth %+.2f a bet, %s is %+.2f)", b, chosen, c);
    }

    private void grade(boolean ok, String note) {
        decisions++;
        if (ok) {
            correct++;
            out.println("  ✓ Correct.");
        } else {
            out.println("  ✗ " + note);
        }
    }

    private static Action parse(String s) {
        return switch (s) {
            case "h" -> Action.HIT;
            case "s" -> Action.STAND;
            case "d" -> Action.DOUBLE;
            case "p" -> Action.SPLIT;
            case "r" -> Action.SURRENDER;
            default -> null;
        };
    }

    private static String prompt(Set<Action> legal) {
        StringBuilder sb = new StringBuilder("Your play (");
        if (legal.contains(Action.HIT)) sb.append("h/");
        sb.append("s");
        if (legal.contains(Action.DOUBLE)) sb.append("/d");
        if (legal.contains(Action.SPLIT)) sb.append("/p");
        if (legal.contains(Action.SURRENDER)) sb.append("/r");
        return sb.append("): ").toString();
    }

    private void showTable(Table table, Hand current) {
        out.println();
        out.println("  Dealer    " + table.upcard() + " ??");
        for (Seat s : table.seats()) {
            for (Hand h : s.hands()) {
                String marker = h == current ? "> " : "  ";
                out.printf("%s%-9s %s%n", marker, s == me ? "You" : s.name(), h);
            }
        }
    }

    private void showResult(Table table) {
        out.println();
        out.println("  Dealer    " + table.dealerHand()
                + (table.dealerHand().isBlackjack() ? "  blackjack" : ""));
        for (Seat s : table.seats()) {
            for (Hand h : s.hands()) {
                String tag = h.surrendered() ? "  surrendered" : h.isBlackjack() ? "  blackjack"
                        : h.isBust() ? "  bust" : h.doubled() ? "  doubled" : "";
                out.printf("  %-9s %s%s%n", s == me ? "You" : s.name(), h, tag);
            }
        }
        out.printf("  Result: %+.1f units%n%n", me.lastRoundNet());
    }
}
