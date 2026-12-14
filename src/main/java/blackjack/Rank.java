package blackjack;

public enum Rank {
    TWO(2, "2"), THREE(3, "3"), FOUR(4, "4"), FIVE(5, "5"), SIX(6, "6"), SEVEN(7, "7"),
    EIGHT(8, "8"), NINE(9, "9"), TEN(10, "10"), JACK(10, "J"), QUEEN(10, "Q"), KING(10, "K"),
    ACE(11, "A");

    private final int value;
    private final String label;

    Rank(int value, String label) {
        this.value = value;
        this.label = label;
    }

    /** Blackjack value, 2..11 (ace counts as 11 here). */
    public int value() {
        return value;
    }

    /** Value with the ace counted as 1. */
    public int pips() {
        return this == ACE ? 1 : value;
    }

    public String label() {
        return label;
    }

    /** Hi-Lo tag: 2-6 are +1, 7-9 are 0, tens and aces are -1. */
    public int hiLo() {
        if (value <= 6) return 1;
        if (value >= 10) return -1;
        return 0;
    }
}
