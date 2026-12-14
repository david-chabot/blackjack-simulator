package blackjack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Dependency-free test runner: {@code make test}. Exits non-zero if anything fails. */
public final class Tests {
    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        handTotals();
        shoeContents();
        sixDeckChartMatchesPublishedCard();
        h17AndSurrenderChart();
        singleDeckDifferences();
        settlement();
        splitRules();
        countAndIndexPlays();
        simulatedEdges();
        System.out.printf("%d passed, %d failed%n", passed, failed);
        if (failed > 0) System.exit(1);
    }

    // --- helpers -------------------------------------------------------------------------

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static void eq(String name, Object expected, Object actual) {
        boolean ok = expected.equals(actual);
        if (!ok) name += "\n   expected: " + expected + "\n   actual:   " + actual;
        check(name, ok);
    }

    private static Rank rank(String s) {
        for (Rank r : Rank.values()) if (r.label().equals(s)) return r;
        throw new IllegalArgumentException(s);
    }

    private static Hand hand(String... ranks) {
        Hand h = new Hand(1);
        for (String r : ranks) h.add(new Card(rank(r), Suit.SPADES));
        return h;
    }

    private static Shoe stacked(String ranks) {
        List<Card> cards = new ArrayList<>();
        for (String r : ranks.trim().split("\\s+")) cards.add(new Card(rank(r), Suit.HEARTS));
        for (int i = 0; i < 60; i++) cards.add(new Card(Rank.TEN, Suit.CLUBS)); // padding
        return new Shoe(cards);
    }

    /** Plays one round for a single seat against a stacked shoe and returns the result. */
    private static double playOne(Rules rules, String shoe, PlayerStrategy strategy) {
        Table table = new Table(rules, stacked(shoe));
        Seat seat = table.addSeat("P", strategy);
        table.playRound();
        return seat.lastRoundNet();
    }

    /** Plays the given actions in order, then stands. */
    private static PlayerStrategy script(Action... actions) {
        return new PlayerStrategy() {
            private int i;

            @Override
            public double bet(Table table) {
                return 1;
            }

            @Override
            public Action decide(Table table, Hand hand, Set<Action> legal) {
                return i < actions.length ? actions[i++] : Action.STAND;
            }
        };
    }

    private static String spaced(String compact) {
        return String.join("  ", compact.split("")).trim();
    }

    // --- tests ---------------------------------------------------------------------------

    private static void handTotals() {
        eq("A,6 is soft 17", 17, hand("A", "6").total());
        check("A,6 is soft", hand("A", "6").isSoft());
        eq("A,6,10 is hard 17", 17, hand("A", "6", "10").total());
        check("A,6,10 is hard", !hand("A", "6", "10").isSoft());
        eq("A,A is 12", 12, hand("A", "A").total());
        check("A,K is blackjack", hand("A", "K").isBlackjack());
        check("7,7,7 is not blackjack", !hand("7", "7", "7").isBlackjack());
        check("K,Q counts as a pair", hand("K", "Q").isPair());
        check("10,9,5 busts", hand("10", "9", "5").isBust());
    }

    private static void shoeContents() {
        Shoe shoe = new Shoe(6, 0.75, new Random(1));
        eq("six decks hold 312 cards", 312, shoe.size());
        int aces = 0, tens = 0, hiLo = 0, dealt = 0;
        Card first = null;
        while (shoe.cardsRemaining() > 0) {
            Card c = shoe.draw();
            if (first == null) first = c;
            if (c.rank() == Rank.ACE) aces++;
            if (c.rank().value() == 10) tens++;
            hiLo += c.rank().hiLo();
            if (++dealt == 234) check("cut card at 75% of 312", shoe.cutCardReached());
            if (dealt == 233) check("cut card not out early", !shoe.cutCardReached());
        }
        eq("24 aces", 24, aces);
        eq("96 tens", 96, tens);
        eq("a full shoe counts back to zero", 0, hiLo);

        // Every card must be able to land in every position (the old shuffle could not do this).
        boolean[] lastSeen = new boolean[52];
        Random rng = new Random(7);
        for (int i = 0; i < 2000; i++) {
            Shoe one = new Shoe(1, 0.75, rng);
            Card last = null;
            while (one.cardsRemaining() > 0) last = one.draw();
            lastSeen[last.suit().ordinal() * 13 + last.rank().ordinal()] = true;
        }
        boolean all = true;
        for (boolean b : lastSeen) all &= b;
        check("any card can end up last after a shuffle", all);
    }

    /** The widely published multi-deck S17 DAS card, cell for cell. */
    private static void sixDeckChartMatchesPublishedCard() {
        StrategyChart c = StrategyChart.generate(Rules.standard().withLateSurrender(false));
        for (int t = 5; t <= 8; t++) eq("hard " + t, spaced("HHHHHHHHHH"), c.hardRow(t));
        eq("hard 9", spaced("HDDDDHHHHH"), c.hardRow(9));
        eq("hard 10", spaced("DDDDDDDDHH"), c.hardRow(10));
        eq("hard 11", spaced("DDDDDDDDDH"), c.hardRow(11));
        eq("hard 12", spaced("HHSSSHHHHH"), c.hardRow(12));
        for (int t = 13; t <= 16; t++) eq("hard " + t, spaced("SSSSSHHHHH"), c.hardRow(t));
        for (int t = 17; t <= 21; t++) eq("hard " + t, spaced("SSSSSSSSSS"), c.hardRow(t));

        eq("A,2", spaced("HHHDDHHHHH"), c.softRow(13));
        eq("A,3", spaced("HHHDDHHHHH"), c.softRow(14));
        eq("A,4", spaced("HHDDDHHHHH"), c.softRow(15));
        eq("A,5", spaced("HHDDDHHHHH"), c.softRow(16));
        eq("A,6", spaced("HDDDDHHHHH"), c.softRow(17));
        eq("A,7", "S  Ds Ds Ds Ds S  S  H  H  H", c.softRow(18));
        eq("A,8", spaced("SSSSSSSSSS"), c.softRow(19));
        eq("A,9", spaced("SSSSSSSSSS"), c.softRow(20));

        eq("2,2", spaced("PPPPPPHHHH"), c.pairRow(2));
        eq("3,3", spaced("PPPPPPHHHH"), c.pairRow(3));
        eq("4,4", spaced("HHHPPHHHHH"), c.pairRow(4));
        eq("5,5", spaced("DDDDDDDDHH"), c.pairRow(5));
        eq("6,6", spaced("PPPPPHHHHH"), c.pairRow(6));
        eq("7,7", spaced("PPPPPPHHHH"), c.pairRow(7));
        eq("8,8", spaced("PPPPPPPPPP"), c.pairRow(8));
        eq("9,9", spaced("PPPPPSPPSS"), c.pairRow(9));
        eq("T,T", spaced("SSSSSSSSSS"), c.pairRow(10));
        eq("A,A", spaced("PPPPPPPPPP"), c.pairRow(11));
    }

    private static void h17AndSurrenderChart() {
        StrategyChart s17 = StrategyChart.generate(Rules.standard());
        eq("S17 surrender 16 vs 9, T, A", "S  S  S  S  S  H  H  Rh Rh Rh", s17.hardRow(16));
        eq("S17 surrender 15 vs T only", "S  S  S  S  S  H  H  H  Rh H", s17.hardRow(15));
        eq("S17 8,8 vs A splits", Play.P, s17.pair(8, 11));

        StrategyChart h17 = StrategyChart.generate(Rules.standard().withDealerHitsSoft17(true));
        eq("H17 doubles 11 vs A", Play.D, h17.hard(11, 11));
        eq("H17 surrenders 15 vs A", Play.RH, h17.hard(15, 11));
        eq("H17 surrenders 17 vs A", Play.RS, h17.hard(17, 11));
        eq("H17 surrenders 8,8 vs A", Play.RP, h17.pair(8, 11));
        eq("H17 doubles A,7 vs 2", Play.DS, h17.soft(18, 2));
        eq("H17 doubles A,8 vs 6", Play.DS, h17.soft(19, 6));

        StrategyChart noDas = StrategyChart.generate(
                Rules.standard().withDoubleAfterSplit(false).withLateSurrender(false));
        eq("no DAS: 4,4 never splits", spaced("HHHHHHHHHH"), noDas.pairRow(4));
        eq("no DAS: 6,6 splits 3-6", spaced("HPPPPHHHHH"), noDas.pairRow(6));
        eq("no DAS: 2,2 splits 4-7", spaced("HHPPPPHHHH"), noDas.pairRow(2));

        // Falls back when the first choice is not allowed.
        Hand threeCard11 = hand("2", "3", "6");
        eq("11 with three cards hits", Action.HIT,
                s17.decide(threeCard11, 6, EnumSet.of(Action.HIT, Action.STAND)));
        eq("soft 18 with three cards stands vs 5", Action.STAND,
                s17.decide(hand("A", "3", "4"), 5, EnumSet.of(Action.HIT, Action.STAND)));
        eq("16 vs T hits when surrender is gone", Action.HIT,
                s17.decide(hand("10", "4", "2"), 10, EnumSet.of(Action.HIT, Action.STAND)));
        eq("8,8 plays as 16 when it cannot split", Action.STAND,
                s17.decide(hand("8", "8"), 6, EnumSet.of(Action.HIT, Action.STAND)));
    }

    private static void singleDeckDifferences() {
        StrategyChart c = StrategyChart.generate(
                Rules.standard().withDecks(1).withLateSurrender(false));
        eq("1 deck doubles 11 vs A", Play.D, c.hard(11, 11));
        eq("1 deck doubles 9 vs 2", Play.D, c.hard(9, 2));
        eq("1 deck doubles 8 vs 5", Play.D, c.hard(8, 5));
        eq("1 deck doubles 8 vs 6", Play.D, c.hard(8, 6));
        eq("1 deck doubles A,6 vs 2", Play.D, c.soft(17, 2));
        eq("1 deck doubles A,8 vs 6", Play.DS, c.soft(19, 6));
        eq("1 deck splits 6,6 vs 7", Play.P, c.pair(6, 7));
        eq("1 deck stands 12 vs 4", Play.S, c.hard(12, 4));
    }

    private static void settlement() {
        Rules r = Rules.standard();
        // Deal order: player, dealer up, player, dealer hole, then draws.
        eq("blackjack pays 3:2", 1.5, playOne(r, "A 9 K 8", script()));
        eq("blackjack pays 6:5", 1.2, playOne(r.withBlackjackPayout(1.2), "A 9 K 8", script()));
        eq("blackjack vs dealer blackjack pushes", 0.0, playOne(r, "A A K K", script()));
        eq("dealer blackjack beats 20", -1.0, playOne(r, "K A Q K", script()));
        eq("20 beats 19", 1.0, playOne(r, "K 9 Q K", script()));
        eq("push on equal totals", 0.0, playOne(r, "K 9 9 K", script()));
        eq("player bust loses", -1.0, playOne(r, "K 6 6 K K", script(Action.HIT)));
        eq("dealer bust pays", 1.0, playOne(r, "K 6 3 K K", script()));
        eq("double wins two", 2.0, playOne(r, "6 6 5 K K 9", script(Action.DOUBLE)));
        eq("double loses two", -2.0, playOne(r, "6 9 5 K 2", script(Action.DOUBLE)));
        eq("surrender costs half", -0.5, playOne(r, "K K 6 9", script(Action.SURRENDER)));
        eq("S17 dealer stands on soft 17", 1.0, playOne(r, "K A 8 6", script()));
        eq("H17 dealer hits soft 17", -1.0,
                playOne(r.withDealerHitsSoft17(true), "K A 8 6 3", script()));

        PlayerStrategy insurer = new PlayerStrategy() {
            @Override
            public double bet(Table table) {
                return 2;
            }

            @Override
            public boolean takeInsurance(Table table, Hand hand) {
                return true;
            }

            @Override
            public Action decide(Table table, Hand hand, Set<Action> legal) {
                return Action.STAND;
            }
        };
        eq("insurance covers a dealer blackjack", 0.0, playOne(r, "K A 9 K", insurer));
        eq("insurance loses otherwise", 1.0, playOne(r, "K A Q 8", insurer));
    }

    private static void splitRules() {
        Rules r = Rules.standard();
        // 8,8 vs 6: split, first hand gets 3 (11) and doubles to 21, second gets K and stands,
        // dealer turns over 16 and busts.
        eq("split, double one hand, win both", 3.0,
                playOne(r, "8 6 8 K 3 K K K", script(Action.SPLIT, Action.DOUBLE)));
        // Split aces get one card each and a ten on them is 21, not blackjack. Dealer makes 20.
        eq("split aces: 21 pays even money, 19 loses", 0.0,
                playOne(r, "A 9 A 5 K 8 6", script(Action.SPLIT)));

        Table table = new Table(r, stacked("8 6 8 K 8 8 8 2 3 4 5"));
        Seat seat = table.addSeat("P", script(Action.SPLIT, Action.SPLIT, Action.SPLIT,
                Action.STAND, Action.STAND, Action.STAND, Action.STAND));
        table.playRound();
        eq("splitting stops at four hands", 4, seat.hands().size());

        Table t2 = new Table(r.withDoubleAfterSplit(false), stacked("8 6 8 K 3 K"));
        Seat s2 = t2.addSeat("P", new PlayerStrategy() {
            @Override
            public double bet(Table table) {
                return 1;
            }

            @Override
            public Action decide(Table table, Hand hand, Set<Action> legal) {
                if (hand.fromSplit()) {
                    check("no double after split when DAS is off", !legal.contains(Action.DOUBLE));
                    check("no surrender after split", !legal.contains(Action.SURRENDER));
                    return Action.STAND;
                }
                check("fresh pair can split, double and surrender", legal.containsAll(
                        EnumSet.of(Action.SPLIT, Action.DOUBLE, Action.SURRENDER)));
                return Action.SPLIT;
            }
        });
        t2.playRound();
        eq("split made two hands", 2, s2.hands().size());
    }

    private static void countAndIndexPlays() {
        HiLoCount count = new HiLoCount();
        for (String r : "2 3 4 5 6 7 8 9 10 J Q K A".split(" ")) count.see(new Card(rank(r), Suit.CLUBS));
        eq("one of each rank counts to zero", 0, count.running());
        for (int i = 0; i < 7; i++) count.see(new Card(Rank.FIVE, Suit.CLUBS));
        eq("running count +7 with 2 decks left is true +3", 3, count.trueCountFloor(2.0));
        count.reset();
        count.see(new Card(Rank.KING, Suit.CLUBS));
        eq("true count rounds down", -1, count.trueCountFloor(4.0));

        // The hole card must stay out of the count until it is turned over.
        Table table = new Table(Rules.standard(), stacked("5 6 5 K"));
        table.addSeat("P", new PlayerStrategy() {
            @Override
            public double bet(Table t) {
                return 1;
            }

            @Override
            public Action decide(Table t, Hand hand, Set<Action> legal) {
                eq("count sees 5,5,6 but not the hole card", 3, t.runningCount());
                return Action.STAND;
            }
        });
        table.playRound();
        eq("hole card (K) and the dealer's bust card (10) are counted once shown", 1, table.runningCount());

        StrategyChart chart = StrategyChart.generate(Rules.standard());
        CountingPlayer p = new CountingPlayer(chart, 12);
        Set<Action> first = EnumSet.of(Action.HIT, Action.STAND, Action.DOUBLE, Action.SURRENDER);
        Set<Action> noSurrender = EnumSet.of(Action.HIT, Action.STAND, Action.DOUBLE);
        Set<Action> hitStand = EnumSet.of(Action.HIT, Action.STAND);
        Set<Action> pairActions = EnumSet.of(Action.HIT, Action.STAND, Action.DOUBLE, Action.SPLIT);

        eq("16 vs T hits at -1", Action.HIT, p.decide(hand("10", "6"), 10, noSurrender, -1));
        eq("16 vs T stands at 0", Action.STAND, p.decide(hand("10", "6"), 10, noSurrender, 0));
        eq("16 vs T still surrenders when allowed", Action.SURRENDER, p.decide(hand("10", "6"), 10, first, 2));
        eq("three-card 16 vs T stands at +1", Action.STAND, p.decide(hand("10", "4", "2"), 10, hitStand, 1));
        eq("15 vs T surrenders at 0", Action.SURRENDER, p.decide(hand("10", "5"), 10, first, 0));
        eq("15 vs T hits below 0", Action.HIT, p.decide(hand("10", "5"), 10, first, -1));
        eq("15 vs T stands at +4 without surrender", Action.STAND, p.decide(hand("10", "5"), 10, noSurrender, 4));
        eq("14 vs T surrenders at +3", Action.SURRENDER, p.decide(hand("10", "4"), 10, first, 3));
        eq("14 vs T hits at +2", Action.HIT, p.decide(hand("10", "4"), 10, first, 2));
        eq("12 vs 3 stands at +2", Action.STAND, p.decide(hand("10", "2"), 3, noSurrender, 2));
        eq("12 vs 3 hits at +1", Action.HIT, p.decide(hand("10", "2"), 3, noSurrender, 1));
        eq("12 vs 4 hits below 0", Action.HIT, p.decide(hand("10", "2"), 4, noSurrender, -1));
        eq("12 vs 4 stands at 0", Action.STAND, p.decide(hand("10", "2"), 4, noSurrender, 0));
        eq("11 vs A doubles at +1", Action.DOUBLE, p.decide(hand("6", "5"), 11, noSurrender, 1));
        eq("11 vs A hits at 0", Action.HIT, p.decide(hand("6", "5"), 11, noSurrender, 0));
        eq("10 vs T doubles at +4", Action.DOUBLE, p.decide(hand("6", "4"), 10, noSurrender, 4));
        eq("three-card 10 vs T cannot double", Action.HIT, p.decide(hand("2", "4", "4"), 10, hitStand, 6));
        eq("T,T vs 6 splits at +4", Action.SPLIT, p.decide(hand("K", "Q"), 6, pairActions, 4));
        eq("T,T vs 6 stands at +3", Action.STAND, p.decide(hand("K", "Q"), 6, pairActions, 3));
        eq("T,T vs 5 stands at +4", Action.STAND, p.decide(hand("K", "Q"), 5, pairActions, 4));
        eq("8,8 vs T still splits at +5", Action.SPLIT, p.decide(hand("8", "8"), 10, pairActions, 5));
        eq("soft hands ignore the count", Action.HIT, p.decide(hand("A", "5"), 10, noSurrender, 6));

        eq("bet 1 unit at a negative count", 1, p.betFor(-3));
        eq("bet 4 units at +2", 4, p.betFor(2));
        eq("bet capped at the spread", 12, p.betFor(7));
    }

    private static void simulatedEdges() {
        // Basic strategy, 6 decks S17 DAS LS: the house edge is known to be about 0.3-0.4%.
        Table basic = Simulator.buildTable(Rules.standard(), 2, 0, 1, 42);
        Simulator.run(basic, 3_000_000);
        for (Seat s : basic.seats()) {
            check(String.format("basic strategy edge %.3f%% is between -0.6%% and -0.15%%", s.edge() * 100),
                    s.edge() > -0.006 && s.edge() < -0.0015);
        }

        // 6:5 blackjack costs the player roughly another 1.4%.
        Table sixFive = Simulator.buildTable(Rules.standard().withBlackjackPayout(1.2), 2, 0, 1, 42);
        Simulator.run(sixFive, 2_000_000);
        double e = sixFive.seats().get(0).edge();
        check(String.format("6:5 edge %.3f%% is between -2.2%% and -1.4%%", e * 100), e > -0.022 && e < -0.014);

        // A Hi-Lo counter spreading 1-12 should come out ahead; the flat bettor beside them should not.
        Table counting = Simulator.buildTable(Rules.standard(), 1, 1, 12, 42);
        Simulator.run(counting, 3_000_000);
        Seat counter = counting.seats().get(0);
        Seat flat = counting.seats().get(1);
        check(String.format("counter edge %.3f%% is positive", counter.edge() * 100), counter.edge() > 0.003);
        check("flat bettor at the same table still loses", flat.edge() < 0);
        check("counter raises the average bet", counter.averageBet() > 1.5);
    }
}
