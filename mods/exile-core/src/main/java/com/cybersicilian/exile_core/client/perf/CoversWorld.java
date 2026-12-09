package com.cybersicilian.exile_core.client.perf;

/**
 * A screen that paints the whole window opaque, so nothing of the world shows behind it. Vanilla still renders the level
 * under every screen each frame; while one of these is open {@code CoversWorldMixin} skips that pass, and with it the
 * chunk rebuilds it schedules. The creation sheet opens at first wake, while the spawn area is still being built, and
 * froze for seconds at a time drawing a world nobody could see (Ian, 2026-12-06).
 *
 * <p>Only for screens that really cover everything: a translucent one (the Ledger) would show a stale frame.
 */
public interface CoversWorld {}
