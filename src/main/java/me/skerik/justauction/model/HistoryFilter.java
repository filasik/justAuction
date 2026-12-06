package me.skerik.justauction.model;

/** Filter for the player's transaction history view. */
public enum HistoryFilter {
    ALL,
    SOLD,
    BOUGHT;

    public HistoryFilter next() {
        HistoryFilter[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
