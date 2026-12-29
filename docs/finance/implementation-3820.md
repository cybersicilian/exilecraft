# Living Finance Implementation

The complete request is [original-brief-3820.txt](original-brief-3820.txt). Issue [#3820](https://github.com/cybersicilian/exilecraft/issues/3820) tracks the full scope. This is an incremental plan, not a claim that any gameplay finance has shipped.

## First Milestone: Acceptance

An actual issuer finances an expedition; a player and an NPC use real, conserved funds to acquire and trade its shares; The Eternal Hoard participates with finite capital; an authorized, discovery-filtered Economy Explorer lists the actual issuer. Exercise persistence and restart, replay, conservation including escrow, and public-feed privacy. Verify the real path, not only a model.

## Ordered Work

1. Trace the authoritative owners of player cash, NPC purses and the game's durable state, including interrupted sync and fallback. Specify a single settlement boundary with stable world, account, issuer, class and operation identities. Check duplicate and conflicting operation IDs, atomic commit and recovery before moving money.
2. Implement persistent private registers and journaled, authenticated primary and secondary settlement using that boundary. Reconcile all money exactly once with the inflation census. Test restart, failed commits, repeated requests and concurrent changes.
3. Connect an expedition issuer and actual player and NPC funds; preserve NPC subsistence and information boundaries. Give The Eternal Hoard finite assets and real settlement fees. Test the full lifecycle and losses.
4. Export bounded, validated, discovery-filtered issuer facts with provenance and as-of time. Do not publish accounts, private positions or orders. Integrate the existing Explorer after coordinating shared files. Test discovery, malformed input and identity boundaries, then exercise the real Worker and desktop/mobile views when authorized.
5. Continue the remaining instruments, governance, institutions, events, information flows and player interactions from the original brief in similarly verified increments. Record remaining work in #3820 and the handoff.

## Current Evidence And Constraints

- `rules/src/econ/finance.rs` is a pure single-issuer prototype, not an authority, durable register, exchange or gameplay integration. Its option collateral belongs in a future census exactly once.
- `EconomySync` calculates local deltas from a last-read base. `econ_sync` adds these deltas and currently accepts no operation ID; retransmitting a successfully applied request after a lost response can duplicate effects. Local fallback runs when the link fails. Finance must not assume these transfers are replay safe or independently debit both sides.
- The existing `econ_*` tables are public; they must not hold private finance data. `EconomyExport.inflation` counts Ledger accounts and player money outside town treasury and purses; the simulation census counts town treasury and individual purses. Trace each finance asset's custody before adding a census entry.
- The economy clock follows game heartbeats and stops after a minute without one. Do not promise offline-world finance until the time and catch-up authority is established.
- The earlier map changes landed in `856826de5`; check current ownership and coordinate before touching the map, Explorer, exporter or shared handoff. No deployment, publication, Gradle builds or game launches are authorized for this work.
