package blackjack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** A blackjack table: deals rounds to its seats, enforces the rules and settles the bets. */
public final class Table {
    private final Rules rules;
    private final Shoe shoe;
    private final HiLoCount count = new HiLoCount();
    private final List<Seat> seats = new ArrayList<>();
    private Hand dealer = new Hand(0);
    private boolean holeCardHidden;
    private boolean shuffledThisRound;

    public Table(Rules rules, Random rng) {
        this(rules, new Shoe(rules.decks(), rules.penetration(), rng));
    }

    public Table(Rules rules, Shoe shoe) {
        this.rules = rules;
        this.shoe = shoe;
    }

    public Seat addSeat(String name, PlayerStrategy strategy) {
        Seat seat = new Seat(name, strategy);
        seats.add(seat);
        return seat;
    }

    public Rules rules() {
        return rules;
    }

    public List<Seat> seats() {
        return List.copyOf(seats);
    }

    public Hand dealerHand() {
        return dealer;
    }

    public Card upcard() {
        return dealer.cards().get(0);
    }

    /** Dealer upcard as 2..11. */
    public int upcardValue() {
        return upcard().rank().value();
    }

    public boolean holeCardHidden() {
        return holeCardHidden;
    }

    public boolean shuffledThisRound() {
        return shuffledThisRound;
    }

    public int runningCount() {
        return count.running();
    }

    public double decksRemaining() {
        return shoe.decksRemaining();
    }

    public double trueCount() {
        return count.trueCount(shoe.decksRemaining());
    }

    public int trueCountFloor() {
        return count.trueCountFloor(shoe.decksRemaining());
    }

    /** Whether the next round will start with a shuffle. */
    public boolean shuffleDue() {
        return shoe.cutCardReached() || shoe.cardsRemaining() < 5 * (seats.size() + 1);
    }

    private Card drawHidden() {
        if (shoe.cardsRemaining() == 0) {
            // Ran out mid-round (only possible with tiny shoes and full tables): reshuffle.
            shoe.shuffle();
            count.reset();
        }
        return shoe.draw();
    }

    private Card drawFaceUp() {
        Card c = drawHidden();
        count.see(c);
        return c;
    }

    public void playRound() {
        shuffledThisRound = shuffleDue();
        if (shuffledThisRound) {
            shoe.shuffle();
            count.reset();
            for (Seat s : seats) s.strategy().onShuffle(this);
        }

        double[] initialBets = new double[seats.size()];
        for (int i = 0; i < seats.size(); i++) {
            Seat s = seats.get(i);
            initialBets[i] = Math.max(1, s.strategy().bet(this));
            s.hands.clear();
            s.hands.add(new Hand(initialBets[i]));
            s.insurance = 0;
            s.roundNet = 0;
        }

        dealer = new Hand(0);
        holeCardHidden = true;
        for (Seat s : seats) s.hands.get(0).add(drawFaceUp());
        dealer.add(drawFaceUp());
        for (Seat s : seats) s.hands.get(0).add(drawFaceUp());
        Card hole = drawHidden();
        dealer.add(hole);

        if (upcard().rank() == Rank.ACE) {
            for (Seat s : seats) {
                Hand h = s.hands.get(0);
                if (s.strategy().takeInsurance(this, h)) s.insurance = h.bet() / 2;
            }
        }

        if (dealer.isBlackjack()) {
            revealHole(hole);
            for (Seat s : seats) {
                Hand h = s.hands.get(0);
                s.roundNet = 2 * s.insurance + (h.isBlackjack() ? 0 : -h.bet());
            }
        } else {
            for (Seat s : seats) {
                s.roundNet -= s.insurance;
                for (int i = 0; i < s.hands.size(); i++) playHand(s, s.hands.get(i), i);
            }
            revealHole(hole);
            if (anyHandNeedsDealer()) {
                while (dealer.total() < 17
                        || (dealer.total() == 17 && dealer.isSoft() && rules.dealerHitsSoft17())) {
                    dealer.add(drawFaceUp());
                }
            }
            for (Seat s : seats) {
                for (Hand h : s.hands) s.roundNet += settle(h);
            }
        }

        for (int i = 0; i < seats.size(); i++) seats.get(i).record(initialBets[i]);
    }

    private void revealHole(Card hole) {
        holeCardHidden = false;
        count.see(hole);
    }

    private boolean anyHandNeedsDealer() {
        for (Seat s : seats) {
            for (Hand h : s.hands) {
                if (!h.isBust() && !h.surrendered() && !h.isBlackjack()) return true;
            }
        }
        return false;
    }

    /** What the rules allow on this hand right now. */
    public Set<Action> legalActions(Seat seat, Hand hand) {
        boolean lockedAce = hand.splitAces() && !rules.hitSplitAces();
        Set<Action> legal = EnumSet.of(Action.STAND);
        if (!lockedAce) {
            legal.add(Action.HIT);
            if (hand.size() == 2 && (!hand.fromSplit() || rules.doubleAfterSplit())) {
                legal.add(Action.DOUBLE);
            }
            if (rules.lateSurrender() && hand.size() == 2 && !hand.fromSplit()) {
                legal.add(Action.SURRENDER);
            }
        }
        if (hand.isPair() && seat.hands.size() < rules.maxSplitHands()
                && (!hand.splitAces() || rules.resplitAces())) {
            legal.add(Action.SPLIT);
        }
        return legal;
    }

    private void playHand(Seat seat, Hand hand, int index) {
        if (hand.isBlackjack()) return;
        while (hand.total() < 21) {
            Set<Action> legal = legalActions(seat, hand);
            if (legal.size() == 1) return;
            Action action = seat.strategy().decide(this, hand, legal);
            if (!legal.contains(action)) {
                throw new IllegalStateException(action + " is not allowed on " + hand);
            }
            switch (action) {
                case HIT -> hand.add(drawFaceUp());
                case STAND -> {
                    return;
                }
                case DOUBLE -> {
                    hand.doubleDown();
                    hand.add(drawFaceUp());
                    return;
                }
                case SURRENDER -> {
                    hand.surrender();
                    return;
                }
                case SPLIT -> {
                    Hand other = hand.split();
                    hand.add(drawFaceUp());
                    other.add(drawFaceUp());
                    seat.hands.add(index + 1, other);
                }
            }
        }
    }

    private double settle(Hand h) {
        if (h.surrendered()) return -h.bet() / 2;
        if (h.isBust()) return -h.bet();
        if (h.isBlackjack()) return h.bet() * rules.blackjackPayout();
        if (dealer.isBust() || h.total() > dealer.total()) return h.bet();
        if (h.total() < dealer.total()) return -h.bet();
        return 0;
    }
}
