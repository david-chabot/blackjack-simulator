package blackjack;

import java.util.Set;

/** How a seat bets and plays. Implement this for bots or for a human front end. */
public interface PlayerStrategy {
    /** Bet for the coming round, in units. Called before any cards are dealt. */
    double bet(Table table);

    /** Called when the dealer shows an ace. */
    default boolean takeInsurance(Table table, Hand hand) {
        return false;
    }

    /** Choose one of the legal actions for this hand. */
    Action decide(Table table, Hand hand, Set<Action> legal);

    /** Called when the shoe has just been shuffled. */
    default void onShuffle(Table table) {
    }
}
