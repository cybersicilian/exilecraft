package com.cybersicilian.exile.rules.realm;

/** The realm records' schema version. Bump it with a migration in {@code codec.RealmCodec}. */
public final class RealmVersion {
    public static final int CURRENT = 2;

    private RealmVersion() {
    }
}
