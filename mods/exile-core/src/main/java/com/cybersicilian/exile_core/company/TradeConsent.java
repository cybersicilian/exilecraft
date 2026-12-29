package com.cybersicilian.exile_core.company;

/** Consent belongs to one exact offer revision; every edit clears both signatures. */
final class TradeConsent {
    private int revision;
    private boolean first, second;
    int revision() { return revision; }
    boolean accepted(boolean isFirst) { return isFirst ? first : second; }
    boolean complete() { return first && second; }
    void changed() { revision++; first = false; second = false; }
    boolean accept(boolean isFirst, int seen) {
        if (seen != revision) return false;
        if (isFirst) first = true; else second = true;
        return true;
    }
}
