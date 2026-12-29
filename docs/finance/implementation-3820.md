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

## Settlement Boundary and Verification Plan · 2026-12-29

The map handoff is complete at 856826de58. The release queue remains separate (#3798).
Preserve the name The Eternal Hoard and the faded inscription “Formerly Lehman Brother's”.

1. Keep private books beside character Ledger balances in SettlementData. Stage edits against a private copy on the game thread, compare exact cash and security totals, then replace together. Reject stale confirmations. Use the same world save for the dawn cursor, detached custody, and player balances. Port the prototype's covered collateral and subsistence checks there. Never send a financial instruction over the additive econ_sync link.
2. Exercise local issuance, price/time priority, resale, cancel, capital loss, a financed salvage expedition and The Eternal Hoard's finite fees. Check deterministic dawn, failed orders, serialization and replay with a standalone Java 21 harness. Keep world transfers within the active authority. A disconnected remote mirror cannot fund trades.
3. Project only a bounded typed public bulletin per visible market. Verify a real rules-produced listing, hidden towns, invalid keys and stale reports through Python and Worker checks. Inspect desktop and narrow browser layouts. Keep private interactions in game.
4. Extend the same book to governance, estates, credit, secured derivatives, physical goods, investing institutions and news. Verify settlement/default and conservation for each. Preserve limitations here and on #3820. Check the actual paired game later under #3798. No release action.

## Authority and Remaining Acceptance · #3820

The private book belongs to a settlement in the overworld save. Its keys are scoped by world, town, charter, class, and monotonically allocated local serial. The server supplies the active character and location. A one-use signature binds the preview to the character, town, account balance, revision and server tick deadline. Only a detached draft may be discarded on error. The account balance and book are replaced together on the server thread. A world without the byte array starts with an empty branch. A newer seal must fail closed. Back up the world before trying the combined build. Opening it with older Commons and saving would drop custody.

Cash in free vaults, business accounts, pending relief and collateral contributes exactly once to the local and exported census. Shares, deposit claims and pledged goods add no money. The old hosted mirror cannot originate financial purse, treasury or stock transfers because additive sync is unsafe to retry. Annal sources balances from the game save. Ignore in-flight checkpoints and retry on a quiet tick. No wall-clock interest is added separately. Town dawn handles absent players and unloaded towns. A skipped day can mature a claim but cannot manufacture missed production.

Use the standalone Java 21 probe in `tools/finance/CheckFinance.java` with the Commons finance package and Gson. Run with assertions and redirect stdout to a temporary file. With the delivery test environment installed, run `python3 -B tools/finance/check_worker.py FILE` on that file. The last line is the actual projected bulletin. Server tests live in `server/test_world_economy.py`. The website path is EconomyExport → world_economy.project → validEconomy → Finance. No private holdings endpoint exists.

### Contract and Recovery Checks

The Java 21 probe covers 90 days of changing conditions, conserved treasury and household balances and a reload at each close. It checks recall, futures margin, private forwards, equal-rank division, senior debt acceleration and actual bid proceeds. Cash is split by cumulative proportional claims in deed order, so rounding cannot create beads. Unsold illiquid assets stay in the estate. During an Annal checkpoint, a deferred close refreshes the report without a second link push or price-history line. Paired play remains pending.

The last three lines from the probe carry public works, option and resale terms, and an empty contracts state. To exercise desktop and phone controls, pass `tools/finance/inspect.mjs` after FILE in the Worker check above. Use an approved isolated Chrome test outside the restricted Mac sandbox. Install Playwright in the test environment or set FINANCE_PLAYWRIGHT to its module path. FINANCE_SHOTS optionally selects a directory for screenshots. The probe uses a fixture town and discovered tile. No player identity or private invitation is published.

### Working Capital

Operations may spend longer-term proceeds after the institutional reserve, near maturities and future purchase commitments. Dividends, expansion and directed share purchases still protect every contracted payment. An automated loan cannot exceed half the lender’s available operating cash. Secured loans need an outside bid and underlying cash backing. A paid registration can use another independent desk, with NPC selection based on missed payments and a stable counter preference. The public desk disclosure is limited to failures, reserve percentage and cash available for operations.

### Public Works, Succession and Resale

Check the same town with no lender, a standing subscription and a funded branch. Compare outlays with the seller’s treasury, tolls and custody. Use `tools/finance/CheckWorks.java` alongside the Commons classes and run with assertions. It exercises Marketplace stock, embargoes, capacity, repairs and road progress. The second sale of a bond transfers a claim, without a second disbursement to the issuer. Resale gains and losses use the buyer’s actual cost.

Commons handles local flows only. The physical route pass appends to the existing TownLinks manifest after scheduled trade. It skips routes serviced by the database. Annal towns may use unsold local enterprise stock without duplicating Annal caravans. The loan notice publishes only the destination’s latest local project and an institutional number or private subscription. A default imposes a fourteen-day pause. A resident with no eligible family leaves the financial account to the treasury. Legends supplies confirmed deaths and living relatives. Migration alone does not trigger a transfer.

### Local Risk and Indemnity

The title's directly held lands hear WarDeclared and Contested through RealmSeasons, once per cause and turn. DelveFallen files an observed plague scar. ReliefHooks files integer stock losses after the ordinary relief calculation. Use one world day per cause to reject repeated strikes. No guessed siege casualties, distant locations or counterparties are published. Credits stay in the treasury's clearing balance until a locally authoritative close. Underwriters post the full cap before advertising. The first qualifying loss settles the deed and returns any unused balance. Keep the paid and expired branches in CheckFinance, and test invalid or identifying incidents through both validators. Registered receivers retain live third-party escrow.

### Staffed Counters

Use the same ShopFronts.sold receipt for ordinary outgoing sales and bulk stall purchases. The town receives all proceeds first, then remits one bead on every full twenty across the term. Check crossed thresholds, reloads, zero sales, keeper changes, expiry and an NPC director declining a loss-making renewal. Staff and available space come from TownShops and ShopRoster. Public filings include gross, commissions, expiry, counter kind and anonymous corporate ownership by class. No resident or director identifiers. Verify combined in-game interactions with #3829, including physical lot availability and proof of a single treasury credit and commission per sale.

### Restless Dead Writs

The director who accepted the writ carries private evidence until filing. DelveQuests supplies only confirmed rest or plunder after testing the existing prize and family conditions. The evidence stays in the local save. The site, artifact, character, family and proof never enter the bulletin. An issuer can have one expedition out, and a living character can carry one writ across all towns. A return cannot be filed twice. The branch pays from patron escrow, with a separate wage and public restitution charge. For paired acceptance, exercise both actual quest resolutions, the no-prize and kin variants, an officer who misses the deadline, a save and restart while away, and a second branch refusing a concurrent writ. Check branch, treasury, officer and patron balances together.

### Resident Budgets

Legends supplies resident parents and spouses through the existing town event listener. Reconstruct this private context for every local close. Use living co-resident adults and existing voice profiles. Run CheckHouseholds with assertions for reciprocal versus one-sided support, protection of dependents, personality, employee preferences, sale into a real bid, cash conservation and public privacy. Household finances affect the published register only through existing market aggregates. No new personal field is exported. Verify large populations cycle through the 24-person trading budget and migrated family records under #3798.

### Follow-Ups

Keep [#3820](https://github.com/cybersicilian/exilecraft/issues/3820) open. These are implementation and verification gates for the original brief.

- Exercise the paired release under [#3798](https://github.com/cybersicilian/exilecraft/issues/3798) when authorised. Prove NPC and player funding with a fresh and a migrated save, interrupted Annal round, replayed signature, character retirement, market-board and Ledger gestures, real daily export, hidden town and restart. Compare census, inventories and positions before and after. Preserve the release owner's queue.
- Bring hosted custody to parity only with authoritative acknowledged transfers. Test denied access, lost reply, rewind and catch-up. Validate full Annal absence catch-up beyond the Commons daily cap.
- Extend private charter operations beyond funded shop counters and restless dead writs to production workshops, additional quest families, guilds, families, kingdoms and religious orders. Extend competing filing desks to venue-specific order books and execution fees. Extend staffing beyond available local labour. Follow migrant owners across town boundaries, add cross-town family transfers and inter-branch credit.
- Extend private charter forwards to individually addressed counterparties. Add registered land mortgages, instalments, estate trustees, sale of residual illiquid assets and recovery on late incoming obligations. Check cascading failures and squeezes across towns.
- Broaden observations beyond commodity couriers, shortages and local closures to further realm events, labour, disease outbreaks, harvests, discoveries, technical change, shipping, espionage and prosecutions. Use actual event provenance for each. Resolve disputed monster classifications against quest evidence and add a hearing for prior claims. Verify construction, relief, political and trade feedback.
- Extend option and fund comparisons with longer performance series and linked cause reports. Keep all views discovery-filtered. Check controller and keyboard access through large paginated registers.
