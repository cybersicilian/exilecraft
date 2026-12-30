package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.finance.Exchange;
import com.cybersicilian.exile_core.sim.SimSetup.SavedSource;

/** A transport outage cannot transfer custody. The hosted mirror accepts additive
 * deltas without receipts. Only a local save can currently commit a finance draft. */
enum FinanceAccess {
    LOCAL(""),
    CHECKPOINT("Checkpoint in progress. Refresh before signing."),
    DISCONNECTED("Waiting for Annal. Refresh after it reconnects."),
    HOSTED("Hosted Economy · Read Only");

    final String notice;
    FinanceAccess(String notice) { this.notice=notice; }
    boolean writable() { return this==LOCAL; }
    boolean localEvidence() { return this!=HOSTED; }
    boolean publishable() { return this==LOCAL || this==CHECKPOINT; }
    void requireSettlement() { Exchange.require(writable(),notice); }

    /** Observed on the server thread before any hosted send, including the first.
     * Taking the target out of config cannot cancel a flight or reclaim custody. */
    static final class Session {
        private boolean hosted,requiresAnnal;
        void restore(SavedSource source,long checkpoint) {
            hosted|=source==SavedSource.HOSTED;
            requiresAnnal|=source==SavedSource.ANNAL || checkpoint>0;
        }
        FinanceAccess observe(boolean configured,boolean annal,boolean attached,boolean busy) {
            hosted|=configured;
            if(hosted) return HOSTED;
            requiresAnnal|=annal;
            if(!annal) return requiresAnnal?DISCONNECTED:LOCAL;
            if(!attached) return DISCONNECTED;
            return busy?CHECKPOINT:LOCAL;
        }
        boolean hosted() { return hosted; }
        void stopped() { hosted=false; requiresAnnal=false; }
    }
}
