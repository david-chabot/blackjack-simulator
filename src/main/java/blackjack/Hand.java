package blackjack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class Hand {
    private final List<Card> cards = new ArrayList<>();
    private double bet;
    private boolean fromSplit;
    private boolean splitAces;
    private boolean doubled;
    private boolean surrendered;

    public Hand(double bet) {
        this.bet = bet;
    }

    public void add(Card c) {
        cards.add(c);
    }

    public List<Card> cards() {
        return Collections.unmodifiableList(cards);
    }

    public int size() {
        return cards.size();
    }

    private int hardTotal() {
        int t = 0;
        for (Card c : cards) t += c.rank().pips();
        return t;
    }

    private boolean hasAce() {
        for (Card c : cards) if (c.rank() == Rank.ACE) return true;
        return false;
    }

    /** Best total: an ace counts as 11 when that does not bust the hand. */
    public int total() {
        int t = hardTotal();
        return hasAce() && t + 10 <= 21 ? t + 10 : t;
    }

    public boolean isSoft() {
        return hasAce() && hardTotal() + 10 <= 21;
    }

    public boolean isBust() {
        return total() > 21;
    }

    /** A natural: two-card 21 that did not come from a split. */
    public boolean isBlackjack() {
        return cards.size() == 2 && total() == 21 && !fromSplit;
    }

    /** Two cards of equal value. Any two ten-value cards count as a pair. */
    public boolean isPair() {
        return cards.size() == 2 && cards.get(0).rank().value() == cards.get(1).rank().value();
    }

    /** Value (2..11) of the paired card. Only meaningful when {@link #isPair()}. */
    public int pairValue() {
        return cards.get(0).rank().value();
    }

    /** Splits this pair: keeps the first card and returns a new hand holding the second. */
    Hand split() {
        boolean aces = cards.get(0).rank() == Rank.ACE;
        Hand other = new Hand(bet);
        other.add(cards.remove(1));
        fromSplit = other.fromSplit = true;
        splitAces = other.splitAces = aces;
        return other;
    }

    void doubleDown() {
        bet *= 2;
        doubled = true;
    }

    void surrender() {
        surrendered = true;
    }

    public double bet() {
        return bet;
    }

    public boolean fromSplit() {
        return fromSplit;
    }

    public boolean splitAces() {
        return splitAces;
    }

    public boolean doubled() {
        return doubled;
    }

    public boolean surrendered() {
        return surrendered;
    }

    @Override
    public String toString() {
        String s = cards.stream().map(Card::toString).collect(Collectors.joining(" "));
        return s + "  (" + (isSoft() ? "soft " : "") + total() + ")";
    }
}
