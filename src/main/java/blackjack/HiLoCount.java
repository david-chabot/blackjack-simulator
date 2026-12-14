package blackjack;

/** Hi-Lo running count of every card that has been turned face up since the last shuffle. */
public final class HiLoCount {
    private int running;

    public void see(Card c) {
        running += c.rank().hiLo();
    }

    public void reset() {
        running = 0;
    }

    public int running() {
        return running;
    }

    /** Running count divided by the decks left in the shoe. */
    public double trueCount(double decksRemaining) {
        return running / Math.max(decksRemaining, 0.25);
    }

    /** True count rounded down, which is what the index numbers are compared against. */
    public int trueCountFloor(double decksRemaining) {
        return (int) Math.floor(trueCount(decksRemaining));
    }
}
