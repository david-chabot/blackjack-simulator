package blackjack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** One or more decks, dealt from the front until the cut card is reached. */
public final class Shoe {
    private final List<Card> cards;
    private final int cutIndex;
    private final Random rng;
    private int next;

    public Shoe(int decks, double penetration, Random rng) {
        this.cards = new ArrayList<>(decks * 52);
        for (int d = 0; d < decks; d++) {
            for (Suit s : Suit.values()) {
                for (Rank r : Rank.values()) {
                    cards.add(new Card(r, s));
                }
            }
        }
        this.cutIndex = (int) Math.round(cards.size() * penetration);
        this.rng = rng;
        shuffle();
    }

    /** A shoe with a fixed card order that never reshuffles on its own. For tests. */
    public Shoe(List<Card> fixedOrder) {
        this.cards = new ArrayList<>(fixedOrder);
        this.cutIndex = cards.size();
        this.rng = null;
        this.next = 0;
    }

    public void shuffle() {
        if (rng != null) Collections.shuffle(cards, rng);
        next = 0;
    }

    public Card draw() {
        if (next >= cards.size()) throw new IllegalStateException("shoe is empty");
        return cards.get(next++);
    }

    /** True once the cut card has come out; the shoe is reshuffled before the next round. */
    public boolean cutCardReached() {
        return next >= cutIndex;
    }

    public int cardsRemaining() {
        return cards.size() - next;
    }

    public int size() {
        return cards.size();
    }

    public double decksRemaining() {
        return cardsRemaining() / 52.0;
    }
}
