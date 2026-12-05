package com.cybersicilian.exile_frontier.boss.fx;

import org.jetbrains.annotations.Nullable;

/**
 * A boss whose clips' particles follow its state: a clip's keyframe names one particle (baked once, from the boss's
 * drafts) and the boss draws another, or none. Kaplan's vents smoke white in the clips and the smoke takes his phase's
 * colour as it is thrown (docs/bosses/23-kaplan.md, Smoke is the phase). Asked on the client by {@code BossFxClient}
 * for every particle keyframe, so keep it cheap: compare and return.
 */
public interface FxSwap {
    /** The particle to throw for the keyframe's {@code effect} (its own id to keep it), or null to throw nothing. */
    @Nullable
    String fxSwap(String effect);
}
