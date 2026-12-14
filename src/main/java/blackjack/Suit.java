package blackjack;

public enum Suit {
    SPADES("♠"), HEARTS("♥"), CLUBS("♣"), DIAMONDS("♦");

    private final String symbol;

    Suit(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }
}
