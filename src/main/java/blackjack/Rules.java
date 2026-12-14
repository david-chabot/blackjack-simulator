package blackjack;

/**
 * Table rules. Immutable; start from {@link #standard()} and change what you need with the
 * {@code with...} methods.
 *
 * @param decks             decks in the shoe (1-8)
 * @param penetration       fraction of the shoe dealt before the cut card comes out (0.75 = the
 *                          cut card sits 75% of the way in)
 * @param dealerHitsSoft17  H17 when true, S17 when false
 * @param doubleAfterSplit  DAS
 * @param lateSurrender     surrender allowed on the first two cards, after the dealer peeks
 * @param maxSplitHands     most hands one seat can end up with by splitting
 * @param resplitAces       whether split aces can be split again
 * @param hitSplitAces      whether split aces can take more than one card
 * @param blackjackPayout   1.5 for 3:2, 1.2 for 6:5
 */
public record Rules(int decks, double penetration, boolean dealerHitsSoft17,
                    boolean doubleAfterSplit, boolean lateSurrender, int maxSplitHands,
                    boolean resplitAces, boolean hitSplitAces, double blackjackPayout) {

    public Rules {
        if (decks < 1 || decks > 8) throw new IllegalArgumentException("decks must be 1-8");
        if (penetration < 0.2 || penetration > 0.95) {
            throw new IllegalArgumentException("penetration must be between 0.20 and 0.95");
        }
        if (maxSplitHands < 1) throw new IllegalArgumentException("maxSplitHands must be >= 1");
    }

    /** A common shoe game: 6 decks, S17, DAS, late surrender, 3:2, 75% penetration. */
    public static Rules standard() {
        return new Rules(6, 0.75, false, true, true, 4, false, false, 1.5);
    }

    public Rules withDecks(int d) {
        return new Rules(d, penetration, dealerHitsSoft17, doubleAfterSplit, lateSurrender,
                maxSplitHands, resplitAces, hitSplitAces, blackjackPayout);
    }

    public Rules withPenetration(double p) {
        return new Rules(decks, p, dealerHitsSoft17, doubleAfterSplit, lateSurrender,
                maxSplitHands, resplitAces, hitSplitAces, blackjackPayout);
    }

    public Rules withDealerHitsSoft17(boolean h17) {
        return new Rules(decks, penetration, h17, doubleAfterSplit, lateSurrender,
                maxSplitHands, resplitAces, hitSplitAces, blackjackPayout);
    }

    public Rules withDoubleAfterSplit(boolean das) {
        return new Rules(decks, penetration, dealerHitsSoft17, das, lateSurrender,
                maxSplitHands, resplitAces, hitSplitAces, blackjackPayout);
    }

    public Rules withLateSurrender(boolean ls) {
        return new Rules(decks, penetration, dealerHitsSoft17, doubleAfterSplit, ls,
                maxSplitHands, resplitAces, hitSplitAces, blackjackPayout);
    }

    public Rules withBlackjackPayout(double payout) {
        return new Rules(decks, penetration, dealerHitsSoft17, doubleAfterSplit, lateSurrender,
                maxSplitHands, resplitAces, hitSplitAces, payout);
    }

    public String describe() {
        String bj = blackjackPayout == 1.5 ? "3:2" : blackjackPayout == 1.2 ? "6:5"
                : blackjackPayout + ":1";
        return decks + (decks == 1 ? " deck, " : " decks, ")
                + (dealerHitsSoft17 ? "H17" : "S17")
                + (doubleAfterSplit ? ", DAS" : ", no DAS")
                + (lateSurrender ? ", late surrender" : ", no surrender")
                + ", blackjack pays " + bj
                + ", " + Math.round(penetration * 100) + "% penetration";
    }
}
