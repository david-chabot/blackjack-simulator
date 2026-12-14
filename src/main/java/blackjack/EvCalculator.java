package blackjack;

/**
 * Expected value of each play for one situation (dealer upcard plus the player's starting
 * cards), in units of the original bet.
 *
 * <p>The cards already on the table are removed from the shoe, and later draws are taken from
 * that adjusted mix with replacement. That keeps the maths small while still picking up the
 * effect of the number of decks. All values assume the dealer has already peeked and does not
 * have blackjack.
 */
final class EvCalculator {
    private static final int BUST = 5;

    private final Rules rules;
    private final int up;                       // dealer upcard, 2..11
    private final double[] p = new double[11];  // p[1] = ace, p[2..9], p[10] = any ten
    private final double[] dealer = new double[6]; // final 17,18,19,20,21 then bust
    private final double[][] hitMemo = new double[22][2];
    private final boolean[][] hitKnown = new boolean[22][2];

    /** @param removed values (2..11) of the player's cards, taken out of the shoe */
    EvCalculator(Rules rules, int up, int... removed) {
        this.rules = rules;
        this.up = up;
        int[] counts = new int[11];
        for (int v = 1; v <= 9; v++) counts[v] = 4 * rules.decks();
        counts[10] = 16 * rules.decks();
        counts[pips(up)]--;
        for (int v : removed) counts[pips(v)]--;
        int total = 0;
        for (int v = 1; v <= 10; v++) total += counts[v];
        for (int v = 1; v <= 10; v++) p[v] = (double) counts[v] / total;
        computeDealer();
    }

    private static int pips(int value) {
        return value == 11 ? 1 : value;
    }

    private static int best(int hard, boolean ace) {
        return ace && hard + 10 <= 21 ? hard + 10 : hard;
    }

    private void computeDealer() {
        // The hole card cannot complete a blackjack, because the dealer peeked.
        int blocked = up == 11 ? 10 : up == 10 ? 1 : 0;
        double norm = 1.0 - (blocked == 0 ? 0 : p[blocked]);
        for (int hole = 1; hole <= 10; hole++) {
            if (hole == blocked) continue;
            dealerDraw(pips(up) + hole, up == 11 || hole == 1, p[hole] / norm);
        }
    }

    private void dealerDraw(int hard, boolean ace, double weight) {
        int total = best(hard, ace);
        boolean soft = total != hard;
        if (total > 21) {
            dealer[BUST] += weight;
        } else if (total > 17 || (total == 17 && !(soft && rules.dealerHitsSoft17()))) {
            dealer[total - 17] += weight;
        } else {
            for (int r = 1; r <= 10; r++) dealerDraw(hard + r, ace || r == 1, weight * p[r]);
        }
    }

    double stand(int hard, boolean ace) {
        int total = best(hard, ace);
        if (total > 21) return -1;
        double ev = dealer[BUST];
        for (int d = 17; d <= 21; d++) {
            if (total > d) ev += dealer[d - 17];
            else if (total < d) ev -= dealer[d - 17];
        }
        return ev;
    }

    double hit(int hard, boolean ace) {
        int a = ace ? 1 : 0;
        if (hitKnown[hard][a]) return hitMemo[hard][a];
        double ev = 0;
        for (int r = 1; r <= 10; r++) {
            int h = hard + r;
            boolean hasAce = ace || r == 1;
            ev += p[r] * (h > 21 ? -1 : Math.max(stand(h, hasAce), hit(h, hasAce)));
        }
        hitKnown[hard][a] = true;
        return hitMemo[hard][a] = ev;
    }

    double doubleDown(int hard, boolean ace) {
        double ev = 0;
        for (int r = 1; r <= 10; r++) ev += p[r] * stand(hard + r, ace || r == 1);
        return 2 * ev;
    }

    /**
     * EV of splitting a pair of the given value (2..11). One further resplit is allowed for
     * when the rules permit it, which is close to the usual four-hand limit.
     */
    double split(int pairValue) {
        int c = pips(pairValue);
        boolean aces = c == 1;
        double other = 0;      // new card is a different rank
        double pairAgain = 0;  // new card makes another pair, played without resplitting
        for (int r = 1; r <= 10; r++) {
            int hard = c + r;
            boolean ace = aces || r == 1;
            double best;
            if (aces && !rules.hitSplitAces()) {
                best = stand(hard, true);
            } else {
                best = Math.max(stand(hard, ace), hit(hard, ace));
                if (rules.doubleAfterSplit()) best = Math.max(best, doubleDown(hard, ace));
            }
            if (r == c) pairAgain = best;
            else other += p[r] * best;
        }
        double perHand = other + p[c] * pairAgain;
        boolean canResplit = rules.maxSplitHands() > 2 && (!aces || rules.resplitAces());
        if (canResplit) perHand = other + p[c] * Math.max(pairAgain, 2 * perHand);
        return 2 * perHand;
    }
}
