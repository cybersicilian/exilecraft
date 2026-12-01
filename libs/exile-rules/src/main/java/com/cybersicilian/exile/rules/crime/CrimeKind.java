package com.cybersicilian.exile.rules.crime;

/**
 * The kinds of crime the pack's law knows (docs/realms.md § R10). Each mod that lets a player do something unlawful
 * reports one of these through Exile Core's {@code CrimeAccess}; the law (Exile Commons) decides what follows.
 * {@link #severity} is the default weight a holding's law starts from (1 petty to 5 gravest); a holding's laws may
 * weigh a kind differently or not count it at all.
 */
public enum CrimeKind {
    /** Being where you were told not to be: a locked house, a lord's hall after dark. */
    TRESPASS(1),
    /** Taking an owned item left out (a stall, a chest, a stockpile). */
    THEFT(2),
    /** Lifting from a person's pockets. */
    PICKPOCKET(2),
    /** Picking an owned lock, whether or not anything is taken after. */
    LOCKPICK(2),
    /** Breaking an owned door, window or container open. */
    BREAK_IN(3),
    /** Carrying or selling a good the holding bans. */
    SMUGGLING(2),
    /** Breaking what someone owns. */
    VANDALISM(3),
    /** Hurting a townsperson or a lawful traveller. */
    ASSAULT(4),
    /** Killing one. */
    MURDER(5),
    /** Setting what someone owns alight; graver than breaking it (#1501). A death in the fire is MURDER as well. */
    ARSON(4),
    /** Forged papers, and tolls and tithes dodged (#1501: Forgery, Tax Evasion). */
    FRAUD(2);

    private final int severity;

    CrimeKind(int severity) {
        this.severity = severity;
    }

    /** 1 (petty) to 5 (gravest). */
    public int severity() {
        return severity;
    }
}
