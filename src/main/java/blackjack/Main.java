package blackjack;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;

public final class Main {
    private static final String USAGE = """
            Blackjack simulator and card-counting trainer

            Commands
              play     play at the table yourself, with every decision checked
              chart    print the basic strategy chart and the count plays
              sim      run bots for many rounds and report edge, hourly win and bankroll needs

            Table rules (all commands)
              --decks N        decks in the shoe, 1-8 (default 6)
              --pen P          how deep the cut card sits, 0.20-0.95 (default 0.75)
              --h17            dealer hits soft 17 (default: stands)
              --no-das         no double after split
              --no-surrender   no late surrender
              --bj 6:5         blackjack payout (default 3:2)

            play
              --players N      seats at the table including you (default 3)

            sim
              --players N      total seats (default 3)
              --counters K     how many of them count cards (default 1)
              --spread N       counter's top bet in units (default 12)
              --rounds N       rounds to play (default 2000000)
              --unit D         dollars per betting unit (default 25)
              --seed S         random seed
            """;

    public static void main(String[] args) {
        if (args.length == 0 || args[0].equals("help") || args[0].equals("--help")) {
            System.out.print(USAGE);
            return;
        }
        try {
            Map<String, String> opts = parse(args);
            Rules rules = rules(opts);
            switch (args[0]) {
                case "chart" -> chart(rules);
                case "sim" -> sim(rules, opts);
                case "play" -> play(rules, opts);
                default -> {
                    System.err.println("Unknown command: " + args[0] + "\n");
                    System.err.print(USAGE);
                    System.exit(2);
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(2);
        }
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> opts = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            String a = args[i];
            if (!a.startsWith("--")) throw new IllegalArgumentException("unexpected argument " + a);
            boolean flag = a.equals("--h17") || a.equals("--no-das") || a.equals("--no-surrender");
            if (flag) {
                opts.put(a, "true");
            } else if (i + 1 < args.length) {
                opts.put(a, args[++i]);
            } else {
                throw new IllegalArgumentException(a + " needs a value");
            }
        }
        return opts;
    }

    private static int intOpt(Map<String, String> opts, String key, int fallback) {
        String v = opts.get(key);
        if (v == null) return fallback;
        try {
            return Integer.parseInt(v.replace("_", "").replace(",", ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a whole number, got " + v);
        }
    }

    private static double doubleOpt(Map<String, String> opts, String key, double fallback) {
        String v = opts.get(key);
        if (v == null) return fallback;
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a number, got " + v);
        }
    }

    private static Rules rules(Map<String, String> opts) {
        Rules r = Rules.standard();
        double payout = switch (opts.getOrDefault("--bj", "3:2")) {
            case "3:2" -> 1.5;
            case "6:5" -> 1.2;
            case "1:1" -> 1.0;
            default -> throw new IllegalArgumentException("--bj must be 3:2, 6:5 or 1:1");
        };
        return new Rules(intOpt(opts, "--decks", r.decks()), doubleOpt(opts, "--pen", r.penetration()),
                opts.containsKey("--h17"), !opts.containsKey("--no-das"),
                !opts.containsKey("--no-surrender"), r.maxSplitHands(), r.resplitAces(),
                r.hitSplitAces(), payout);
    }

    private static int players(Map<String, String> opts) {
        int n = intOpt(opts, "--players", 3);
        if (n < 1 || n > 7) throw new IllegalArgumentException("--players must be 1-7");
        return n;
    }

    private static void chart(Rules rules) {
        StrategyChart chart = StrategyChart.generate(rules);
        System.out.println(chart.render(System.console() != null));
        System.out.print(new CountingPlayer(chart, 12).render());
    }

    private static void sim(Rules rules, Map<String, String> opts) {
        int players = players(opts);
        int counters = Math.min(players, Math.max(0, intOpt(opts, "--counters", 1)));
        long rounds = intOpt(opts, "--rounds", 2_000_000);
        long seed = opts.containsKey("--seed") ? intOpt(opts, "--seed", 0) : System.nanoTime();
        Table table = Simulator.buildTable(rules, players - counters, counters,
                intOpt(opts, "--spread", 12), seed);
        Simulator.run(table, rounds);
        System.out.print(Simulator.report(table, doubleOpt(opts, "--unit", 25)));
    }

    private static void play(Rules rules, Map<String, String> opts) {
        StrategyChart chart = StrategyChart.generate(rules);
        Table table = new Table(rules, new Random());
        Trainer trainer = new Trainer(new Scanner(System.in), System.out, chart);
        Seat me = table.addSeat("You", trainer);
        for (int i = 1; i < players(opts); i++) table.addSeat("Bot " + i, new BasicPlayer(chart));
        trainer.run(table, me);
    }
}
