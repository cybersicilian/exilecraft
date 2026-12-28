package com.cybersicilian.exile_core.client.perf;

/** A hint for NeoForge's singleton block-state registry. A remap can invalidate it at any time. */
public interface ClientStateId {
    int exile$stateId();
    void exile$setStateId(int id);
}
