package blackjack;

import java.util.Set;

/** One cell of a strategy chart: the preferred action and what to do when it is not allowed. */
public enum Play {
    H("H", Action.HIT, Action.HIT),
    S("S", Action.STAND, Action.STAND),
    D("D", Action.DOUBLE, Action.HIT),
    DS("Ds", Action.DOUBLE, Action.STAND),
    P("P", Action.SPLIT, null),
    RH("Rh", Action.SURRENDER, Action.HIT),
    RS("Rs", Action.SURRENDER, Action.STAND),
    RP("Rp", Action.SURRENDER, Action.SPLIT);

    private final String code;
    private final Action first;
    private final Action fallback;

    Play(String code, Action first, Action fallback) {
        this.code = code;
        this.first = first;
        this.fallback = fallback;
    }

    public String code() {
        return code;
    }

    public boolean wantsSplit() {
        return first == Action.SPLIT || fallback == Action.SPLIT;
    }

    /** The action to take given what is legal, or null if this cell cannot be played. */
    Action resolve(Set<Action> legal) {
        if (legal.contains(first)) return first;
        if (fallback != null && legal.contains(fallback)) return fallback;
        return null;
    }
}
