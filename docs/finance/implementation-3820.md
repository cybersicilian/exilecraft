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

Run `python3 -B tools/finance/check_rules.py > FILE` from the repository root with Java 21, using the normal local queue. The runner accepts `--gson PATH` or uses one cached Gson 2.11.0 jar. No network, Gradle or Minecraft is needed. It compiles the finance package in a temporary directory, exercises every pure rule probe with assertions enabled and writes only the filings to FILE. The separate CheckWorks probe needs the corresponding Commons source and a matching game classpath. Treat a local rule pass, compiling screen sources and a live screen test as separate evidence. With the delivery test environment installed, run `python3 -B tools/finance/check_worker.py FILE` on that file. The last line is the actual projected bulletin. Server tests live in `server/test_world_economy.py`. The website path is EconomyExport → world_economy.project → validEconomy → Finance. No private holdings endpoint exists.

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

### Graphical Trading and Autonomous Participation

Acceptance for [#3820](https://github.com/cybersicilian/exilecraft/issues/3820) now includes every instrument. New contract kinds must define a label, terms, risk disclosure, eligible actors, origination, servicing, settlement and refusal tests. The product catalogue is exhaustive over the clearing enum. Every consequential action goes through the character’s existing draft and signature check. Personal custody and each authorised charter are separate accounts in the same window. No browser authority.

**Acceptance gates**

1. Reach Stocks, Options, Contracts and Portfolio by the Ledger town page, town register, board or paper-bearing gesture. Without typing, switch account, change terms, review the actual before and after, refuse or sign, then inspect custody. Reject stale replay, role loss, wrong character, branch change and hidden offers.
2. With players absent, compare identical endowments with and without a viable counterparty. Verify cash, goods, issued shares, debt, interest, default and recovery through a close and reload. A quote alone does not constitute use. Trace private evidence separately from any bounded local public summary.
3. Verify the Worker and phone layouts against actual branch filings. Test the paired game in the release owner's queue when authorised, including native keyboard, controller mapping, narration, smallest scale, long labels, timeout, disconnect, save migration and a large paginated register. Check any subsequent additions against all three gates.

**Instrument Checklist**

This table records implemented controls and the strongest local evidence. The paired game acceptance box remains open on every line. D means CheckDesk, I means CheckInstitutions, F means CheckFinance, H means CheckHouseholds and W means CheckWorks. I uses resident-managed firms with real endowed lots and bids, including seeded counterparties. Campaign frequency remains unmeasured.

| Instrument | Graphical Actions and Settlement | Economic Motive and Evidence |
| --- | --- | --- |
| Common / preferred shares | Found Charter, Stocks class picker, chart, priced depth by desk, directed or consolidated orders, cancel, vote, dividend and net Returns | Households protect dependents. Staff favour employers, conservative holders can seek preferred dividends. D, F and H cover ownership, fills, dividend priority and distressed sale. |
| Investment / index funds | Found Charter and trade fund shares, switch to managed account to rebalance | Profitable targets for active funds, a basket for trackers. Index can lend against demand. I and F cover lending and positions. |
| Calls and puts | Write, price, set whole premium, expiry, inspect payoff, take, close or exercise. Review writer cover and holder payoff. | Covered writer versus an optimistic fund, secured put versus a worried holder. I exercises both. D checks account separation, F covers lapse. |
| Futures | Buy Goods, offer or take, add margin, automatic delivery or closeout, Deliver Goods | Trader locks local surplus. A manufacturer buys cover for shortage or storm. A shop can hedge a lean crop. I checks existing stock, F checks margin and recall. |
| Forwards | Public, named charter or one-use personal offer, take, counter, agree, refuse, retract, close and deliver | I compares directed ore delivery with the same producer without funding. One ingot and two beads of wages versus zero. Private terms remain off the wire to third parties. |
| Bonds | Issue as a firm, invest, list, unlist, buy or assign. Receipts show redemption or default. | Strapped firms seek working capital. Lenders screen earnings and coverage. D, F cover resale and creditor loss. |
| Treasury debt and public works | Town originates. Buy, sell, subscribe up to a cap or revoke. Town services automatically. | Solvent desks favour useful deliveries. Unrest can suspend lending. F and W cover actual delivered quantities, housing, roads, tolls and default. |
| Convertibles | Issuer locks unplaced shares. Lender exercises or holds, lists or assigns. | A profitable firm short of inputs can reserve treasury stock. Fund screens repayment. I checks payment, F conversion. |
| Lending and shorts | Lend, take or Borrow and Sell, post margin, Buy to Cover, return or face recall | Broker needs a real bid and loss-making target. I follows an index loan all the way through buyback, F checks default. |
| Family, craft and shrine shares | Ordinary share tickets, director votes and transfers. A joint foundation files its original mandate. | CheckAssociations follows two separately budgeted residents, real title, lending and succession. The three joint mandates require residents with the corresponding social ties. |
| House equity | Account → House Equity, fund from the shared Ledger, found, trade, vote, govern and manage the issuer | Authority follows the registered leader and officers. The house owns equity only. Contract obligations stay with each commercial issuer. CheckHouseBooks and CheckWorks compare the actual ranks, assets, failed authority, succession and service. |
| Household transfers | Automatic for registered resident moves. Desk fees appear on financial statements. | CheckRemittances verifies a commercial courier and funded spirits, including a closed route. Only NPC purses use this service. Player vaults remain branch-local. |
| Vault and term deposits | Deposit, withdraw. Bank originates term savings. Deposit holder may assign. Automatic maturity. | Residents compare term, rate and bank solvency. No automatic vault interest. F checks reserves, deposits and runs. |
| Loans and mortgages | Pledge stock, offer, fund, assign, choose Daily or Maturity, pay an instalment or settle early. The balance and collateral clear together at maturity. | Operating firms seek liquidity against existing shares. Mortgage limited to shop and factory stock. I checks pledges, bank approval and seizure. No land lien yet. |
| Expedition / stores insurance | Quote cap and premium. Venture or treasury accepts. Claim from My Deeds or Positions. Check the first cause, actual payout and exclusions. Unfiled proof settles on expiry. | Danger motivates protection. Hoard and insurers lock the cap. F covers paid, contested and expired policies, relief and replay. |
| Letters of credit | Post cover, take, select beneficiary or allow expiry | I contrasts an undercapitalised bank with a funded supplier payment for existing produce. Only profitable shortage trades qualify. |
| Commodity swaps | Offer, take, both lock face, automatic fixing and capped payment | A venture reacts to a delivered ore report. A factory hedges cost. I checks waiting for the courier and settlement. |
| Ore writs | Lock bounty, take as venture, wait for next staffed trip, inspect delivery, failure or expiry | A forge facing exhausted stock can bid. An independent crew compares risk, available buyers, costs and fee. CheckSalvage verifies both sides, guild priority and a matched control. |
| Restless dead writs | Post bounty, venture accepts, director files real proof, remaining escrow returned | Treasury commissions from surplus. F checks kin and wages, denial, lapse and replay. A character must perform the quest. NPCs cannot invent proof. |
| Sealed dispatch | Pay for a leaked quote, inspect News, risk a six-bead deposit on new venture orders or await the public copy | A funded local broker may leak an actual early arrival. A speculative fund pays before learning whether to trade. CheckIntelligence covers both decisions, an unfunded source and a managed trade. |
| Receiver sales | Contracts → Estates, choose seller lot, quantity, review custody and sign | A staffed producer compares net output and competing town offers. CheckCascade compares a surviving bank with deposit default and later recovery. |
| Evening work | Managed workshop or factory → Hire Evening Crew, cap and sign, or cancel before the hire | CheckHire follows actual marginal input cost, wage, rent and local sale for a resident and a signed player mandate. Check refusal when a second worker or room is unavailable. |
| Counter agreements | Eligible firm picks a staffed counter. Sale commissions and expiry are automatic. | Staffed resident firms risk six beads. F and W check replacement, receipts and poor renewals. |
| Corporations and succession | Manage portfolio, acquire shares, Seek Control as a corporation, stand for election, retain, expand, merge or name another sleeper | CheckControl verifies acquisitions, a merchant foundation, a financed shift, a bank and a contested board. F checks takeover and inheritance. Resident families use actual relatives. |

**Remaining Evidence**

No live input, rendering or controller test has been run for these screens. Verify server and client from the same source. The older chat ledger remains a fallback. Receipts are local and bounded to sixteen entries. Settled cash flows start when accounting is installed and exclude earlier history. There is no inferred historical cost basis. Automatic exercise decisions use local executable bids. Large contracts and sensitive household funds are outside the autonomous mandate. Unfilled contracts may simply expire. Test naturally occurring participation and role distribution over long campaigns separately from endowed rule fixtures.


### Funded Negotiation and Spirit Accounts

CheckTerms exercises counters from the invited account, stale and wrong-party denial, refund on decline, withdrawal and expiry, reload, delivery, early repayment and a resident-directed factory bargaining with a trader. Only the revised price and fee enter the buyer’s lien. The writer’s goods stay there throughout. Vellum and Tithe have separate dividend balances and use those balances for risky rival deposits and expedition ownership. The reserve mandate depends on the branch’s actual liquidity and danger.

The bounded institutional feed discloses at most five local outcomes with day, deed type and side. Counterparty, amount, order number and private invitations are absent. Python and Worker both reject a mismatched event, an arbitrary name or a spirit at another bank. The browser check reads the outcome column on mobile where the ordinary price table hides its final column. Keep the shared finance table for this view. Local checks cover 34 Java groups, 47 Python cases and the HTTPS Worker at 1320, 390 and 320 pixels. Live pack checks remain open.

### Cross-Town Lending, Runs and Liquidation

CheckBranches covers a real principal transfer between two detached books, the delay before different lenders see an offer, road closures, restart, revocation, director change, stale offers, payment exactly once and a six-bead loss on an eight-bead loan. The source holds a claim. The borrower holds the sole deed. A closed route can strand actual cash in collection custody. An untouched replay moves nothing. The board mandate is local and does not display the destination’s identity. Risk lists these exposures separately. Only an open, locally authoritative pair is replaced. No hosted balance or transport manifest is altered.

CheckRecovery covers early principal withdrawal, an offline run by two households, absent funds and default. Failed borrowers retain ranked liabilities to unsecured holders. Recovery uses actual incoming cash, a funded bid for a holding or the town's unmet request for an essential it can afford. A secured creditor takes collateral as final satisfaction. A later receipt can be inherited. The estate pass runs once per close so collection chains can take several days. There is no circular instant credit. The Hoard retains its counter while outstanding liabilities reduce usable capital. Recheck reverse ordering, compound defaults and campaign scale in paired play.

### Local Evidence and Founding Decisions

- A founder compares the trading surplus, local stock, expected proceeds, wages, available capital, peers and risk before paying the filing desk. A public borrowing request gives a wealthy resident a reason to form a cooperative or bank. The lender still screens the debt independently. A resident can decline every opportunity. Existing employers and investments continue when the forecast changes.
- In Portfolio → News read observed events, forwarded ore prices, unverified circulars and local borrowing. Leave source IDs, the spirits’ faster private letters and unrelated towns out. Claims in the Explorer distinguish title records, the watch, survey and crop calendar from relief losses. Only a successful raid spawn files a horn report. A revolt or partition affects the title’s own land. A lean season is a local calendar forecast, not a measurement of missing stores.
- Underwriting splits the existing risk draw into wilderness, beast and tax losses. Preserve the first dated loss under the signed policy ID, through reload, to the exclusion of later losses. Deny new overlapping cover. A premium of at least a quarter buys the toll rider. A civil servant with fangs is still a civil servant. Honour older losses strictly inside the signed term as unclassified where the old save lacks evidence. Never backdate new cover. Keep individual claim evidence off the public feed.
- CheckEffects covers a mill with labour and inputs, each missing in turn, a seasonal physical hedge against normal conditions, a local treasury loan versus no demand, overlapping cover, private previews, NPC filing, expiry and title conditions. CheckHouseholds supplies actual venture opportunities to the rotated resident sample. The checks use a focused source harness. A full game session is a separate gate.

### Trading Desks

Use the registrar for opening inventory and honour old orders at the founding desk. A directed instruction only crosses that desk. Consolidated matching compares limit prices, then serials. Remaining lots post to a solvent registrar with fewer missed payments, then lower fees, then earlier charter number. The price is the resting order’s gross limit. Quote total fills and seller commission before signing. Compute the fee per share so order splitting cannot change it. Primary proceeds are exempt. A closing venue releases third-party orders before liquidation or merger.

CheckVenues exercises the same customer on two different books, directed and automatic execution, fee receipts, partial fill custody, old save migration and an exchange failure with a second venue still live. Public filings disclose at most three levels per side per class and commission income per registrar. Historical filings without venue fields stay valid.

### Financed Expansion and Physical Stores

- In the personal account select New Contract or Charter → Expand. Only a director can reserve funds. The ticket shows the charter, current cost ceiling, wage, permit, refund and deadline. Cancel Expansion returns the unspent order. The receiver releases it before checking insolvency. A merger cancels an unfinished order. Expansion applies to companies with an operating line.
- A resident director needs undistributed earnings, working capital after the build, buyers and inputs. The permit and all construction costs are paid locally. Construction and production cannot use the same shift. Merchandise trades, dawn draws and public works exports share the physical survey's receipt mechanism. Only a completed survey can establish an outstanding drawer receipt. Unloaded drawers reconcile once.
- CheckCapital compares a real commitment and a cancellation, missing crew, price cap and expiry, tests recovery before default, then compares output and wages with two shifts. CheckWorks exercises the current StoreCount save through a shipment, collection and subsequent draw. Report only operating capacity and pending capital in public filings. The building fund is in custody, outside reported free cash.

### Principal Service and Executable Quotes

Store voluntary principal payments on the signed secured deed. Maintain original face, fixed interest, due date and full pledge. The live balance drives cash retention, distributions, liquidation, early repayment, loss recognition and the private preview. CheckService compares voluntary resident payments and refusal, one-use confirmation, inherited liability and a default after paying part of principal. The optional eighth field of a secured issuer term is cumulative principal already repaid. Seven-field terms and ten-field bond sale records keep their original meanings. No personal loan or pledge enters the public register.

For genuine world shifts, FinanceStock binds the current fractional stock and reserve to the same TradePrices bid and ask used for local player orders. LocalLots walks the resulting boundary a unit at a time and stops at an absent bid, a cash limit or a committed treasury balance. An unsold output remains in the producer’s custody. A detached fixture can supply a flat curve. CheckWorks compares the real price curve to Market quotes. Carrying storage, off-screen catch-up, hosted custody and large campaigns still need paired verification.

An Outpost Deed pays for chunk upkeep. Ownership.deed follows room occupancy. Neither establishes a transferable land title, so a mortgage on operating shares cannot seize a home or redirect a character’s upkeep.

### Daily Principal

- Choose Daily or Maturity on each secured ticket. Unsigned offers calculate a schedule from prospective signing. A late signature sets the actual start. Old deeds keep their original maturity. A signed daily deed uses cumulative principal less receipts. Tomorrow’s payment is reserved. A short close accelerates the outstanding balance with existing creditor priority. Fixed interest is collected once. Early payments move the next due date, even after assignment.
- Profitable resident producers with a recent shift and earnings to cover principal can offer the daily schedule. Others retain maturity terms. CheckInstitutions covers both choices with a real collateral bid. CheckService covers missed first payment, the same close twice, skipped days, reloaded assignment and final release on both loan types. CheckDesk verifies the default. Public terms carry the opening day and cumulative principal, never account keys. Producer and Worker reject forged dates, excess repayment and private fields. The local browser fixture shows the next payment after an advance.

### Resident Credit and Personal Invitations

- CheckCredit compares two copies of the same factory, inventory, treasury, outside bid and purses. With the rival bank cash in reserve, no ore moves. Release its lending capacity and the firm borrows six against shop equity, buys one ore for five, pays the smith two and the counter one, and sells one ingot for thirteen. Six reloads later the bank has earned one interest and the pledge is released. Another test shifts the same sovereign loan from a stronger bank to The Eternal Hoard following an adverse credit record. All lenders retain the option to decline.
- Underwriting runs after desk business and before hiring. Rank funded lenders by misses, free liquidity and fees. Rank applications by daily offered return subject to collateral and credit limits. A director’s own bid cannot establish an independent exit. A firm that does no work leaves the worker available. Firms with older last shifts hire first. Trade, clerk continuity and wages break ties among available hands. Clearing goes to an independent local desk. The producer sees costs in its private receipts.
- CheckInvites tests the personal product form and private customer, counter funding, refusal, coalesced estates, expiry, inheritance and delivery. Only a live server window can resolve the temporary number. The signature binds to the character and the current invitation. Verify concurrent invitation cancellation, stale windows, party changes, rejection across branches and sign-once access in two-client play. A recipient needs to refresh after a new offer arrives.
- To include real loan outcomes in the local Explorer verification, concatenate CheckCredit --export stdout before CheckFinance stdout when invoking tools/finance/check_worker.py. The two visible receipts must read Borrower and Lender. Verify 320, 390 and 1320 widths and the undiscovered twin market. No automated Java check launches Minecraft.

### Household Remittances

- Resident income and inherited cash at another town can travel to the owner’s new household. This requires an unambiguous adult in the local registry, open roads both ways and free capital at every stop. A change of address is private and carries no money. Recheck the owner and route before committing either draft. An heir must file a fresh address. Cash for debt and margin stays behind, securities remain at the issuing exchange, the receiving purse gets the remainder after one bead of postage. Return household funds before calculating the risk budget.
- CheckRemittances compares the six-day return courier to a one-day funded spirit route. It tests closure and duplicate rejection, a stale address, restored drafts, a hungry recipient’s purse, an inherited notice, reserved debt and the final return of pledged shares. The server and Worker validate cumulative desk postage alongside fee income. No address, balance by customer or route crosses into filings.
- CheckPost compares a two-day spirit route against a ten-day courier round trip. PostalNetwork selects the quickest chain within 120 days. It rechecks all relays at delivery, restarts a changed itinerary and can wait seven days for the original route. Old direct notices remain restricted to the original destination and service. Mail carries no bearer assets.
- A reciprocal spouse in another town can request a dated, capped reserve shortfall. Recheck need on receipt, protect dependents and debt, refuse a hungry donor or failed intermediary. A successful payment takes one bead of postage plus up to half the surplus. Compare both purse changes, the bank’s earned postage and aggregate money after reloading. Duplicate addresses do not qualify. Only aggregate postage reaches the Explorer.
- Pair-test actual migration and inheritance under #3798. Verify an old save with outstanding dividends, interruption on the day a notice matures, duplicate town registries, both ends of the route out of player range, house support and a bank failure in transit. Hosted balances stay in their owning ledger.

### Measured Crop and Freight Risk

- DailyTick passes the current local day’s gross grain, produce and completed shipments to the receiving branch. The retry path without a new report supplies no observations. A calendar forecast remains separate from a measured fall. The branch needs consecutive reported days and a previous crop of at least two units. A fall of half or more supports seven days of hedging for the affected crop. Select the recipe that actually makes each commodity. No gross harvest is inferred from a mirror or a missing return.
- Add transport shortfalls by good. One whole unit missing from inbound freight makes that good a hedging concern for three days. Lenders discount trader capital by half for seven days before extending unsecured credit. Existing store insurance cannot pay for freight loss. Route endpoints and individual goods in the shipment stay off the public filing. These are ordinary transport losses. They do not prove piracy or a shipwreck.
- CheckEffects compares actual futures delivery under different reports, a missing day and an unrelated loss. It combines two half-unit shortfalls, checks stores and borrower eligibility before and after the credit review. Check the actual daily hook against local, physical and simulated producers in paired play. The local Worker uses Java filings from CheckFinance.

### Joint Foundations

- A local application needs eligible capital and no willing incumbent. Two residents with a shared purpose can subscribe. The lead pays seventeen for two shares and the fee. The partner subscribes eight on the existing book for one share. Both need the household risk budget. Neither spends it a second time. A rejected loan on the trial book cancels the whole proposal before any cash changes hands.
- A merchant and spouse need reciprocal ties. A guild requires two respected workers of one craft. The Order of the Last Penny requires a recorded place of worship and two clerics in good standing. No new town room is inferred. A private bank can lend to public or commercial borrowers. A guild mutual lends privately. An order lends to treasuries. These lending rules also apply to distant applications.
- CheckAssociations compares identical demands with and without hungry partners, existing willing banks, reciprocal marriage, serviceable issuer and shrine. It verifies 2:1 votes by title, protected balances, actual underwriting, two beads of realised interest, inheritance, reload and census. Prefix the combined Worker probe with CheckAssociations --export stdout for all three filings. No participant identity or relationship is exported. Paired game still needs demographic reach, GUI and migration checks.

### Private Share Returns

- Open Portfolio → Returns → Details for each common or preferred holding, including closed positions. Check signed cash change and percentage of gross outlay against purchases, founding fees, net sales and dividends. Open positions use the most recent local trade up to two days old. Display executable bid coverage separately, using only free units, actual desk priority and commissions up to a crossing self-order. Quotes can move. Contract premiums and loan costs stay separate. Corporate issuance is financing.
- CheckPerformance round-trips the private statement and save, including a partial sale, a dividend, a stale print, a migrated book without basis, an heir and a final sale. Confirm private records stay off the public tape. Verify 1–4 for main tabs, bracket keys for adjacent classes, tab focus, narrated actions and controller access in paired play. Keyboard shortcuts do not sign a ticket.

### Funded Salvage

- Commission a venture with a local ore fixing. Only a staffed shift may spend fresh ore. The same loss draw governs existing indemnity and delivery. Guild priority precedes the three-unit contract. The crew receives one quarter of a successful bounty. Ordinary shift costs stay in operations. A loss or expiry returns the funded award. Character quest evidence is separate.
- CheckSalvage compares two equal-money economies with the same crew and metal demand. Change only the forge’s reserve. In the funded run it pays fifteen, the shift delivers three ore and the smith turns one into an ingot. Seven beads of pay reach workers versus two and no ingot in the control. Test a casualty, held inventory, lack of food, late filing, replay and both graphical tickets. Check the ASSAY filing under fresh ore in the Worker at widths 320, 390 and 1320. Compare the eleven before costs with six in earnings.
- Pair-test actual controls and regional stock receipts with #3798. Recheck that registered crew names, evidence and hidden settlements never reach the website.

### Inside Information

- A private spirit dispatch and a later public courier must carry the same dated observation. Require a solvent seller and an active receiving branch. Disallow direct access to undelivered letters, rumours and superseded copies. Authenticate private News against the selected account. No recipient, price, origin or unverified claim appears in the corresponding public audit notice. Ordinary audit headlines and earned broker fees can appear.
- CheckIntelligence debits the fee before the fund sees news, compares high and low observations with the same market without a report, rejects premature and public copies, checks preview secrecy and settlement across succession. Record the controlling mandate when a new venture order is placed. Only an actual fill before publication forfeits the six to the town. Cancelled, unfilled and older bids remain exempt. Both cash outcomes survive reloading.
- The investigation covers exchange orders. Separately test derivatives, proxy relationships outside registered mandates and consequences in other jurisdictions before claiming wider enforcement.

### Exercise and Payoff Review

- Preview the contract payout on the private receipt. Payoff uses the ticket’s strike, units, side and whole premium. Compare both sides at zero, the strike and the high scenario. Stepping through prices changes no orders. Return to the same receipt before signing. If time expires request a fresh preview.
- CheckDesk covers physical delivery for both directions, opposing payoffs, a premium exceeding the put proceeds, non-integral break-even and maximum contract size. With the release owner verify the chart at minimum GUI size, focus narration of price and outcome, Escape back to review, controller navigation and a timed-out signature. No live UI test is implied by a source check.

### Deposit Contagion and Receivers

- The same receiver price and quantity limit apply to every buyer. Only free goods with a local quote qualify. A staffed producer takes a usable input if it has adequate cash after debt, wage and toll, the expected output price covers the shift and a competing local offer is no cheaper. The rest remains available. Old saves start with zero reported private sale proceeds.
- CheckCascade runs a trader default and an exposed deposit bank. With the shift staffed, one sale of ore for eight pays down the trader’s bond and the bank honours a deposit of eight plus one. In the control the bank fails seven short. A signed personal purchase and reload permit a later distribution to the depositor. The bank remains closed. Validate money and goods, duplicate rejection and the private statement after each close.
- The discovery-filtered Explorer reports the private sales subtotal inside revenue, remaining debt, last trade and book closure with no buyer identity. Reject active issuers claiming proceeds, extra fields, excess proceeds and hidden markets. Compare the responsive report and check that the last trade does not count toward the market capitalisation of a closed charter.

### Trading Day

- CountingHouse applies one clock check to both previews and signatures. It cannot advance a delayed register by signing a transaction. CheckDesk verifies a new unsynchronised book, rewind, an older close, an active Annal checkpoint and a retry at the same revision. The focused suite checks balances, the unchanged original save and successful retry. Check the actual server tick and interrupted Annal round with #3798.

### House Authority

- Always open to Personal. The selector can switch to the active character’s own house if they currently hold an office. This explicit account choice replaces the drawer gesture at the trading desk. The server rechecks the registry on every request, binds the signature to the principal and invalidates pending personal invitations on switching. No client-supplied UUID, party, alternative account character or former officer grants access.
- The existing town account funds a separate house equity vault. Equity ownership and votes survive leadership changes. Show the dissolution rule before signing. Restrict direct house instructions to equity and governance, and sign corporate debt, insurance and lending in a managed company’s own account. At confirmed dissolution cancel open orders, transfer the remaining trading vault and register to the town, leave ordinary house Ledger balances unchanged and preserve all corporate obligations.
- CheckWorks exercises promotion, demotion, party and same-account character refusal with Company. CheckHouseBooks funds and governs an independent bank, verifies private receipts and disclosure filtering, reloads, disbands the house and pays an outstanding depositor. Test officer handoff, demotion during review and rejoining from the live Company screen with #3798.

### Household Costs and Lending

- Use the executable economy’s local price schedule including the existing price level. Preserve at most eight dated totals for grain, produce and meals. Compare exactly seven days apart, never a partial basket or a missing observation. A rise of at least 25% signals a three-day withdrawal risk. Reduce headroom for new local loan applications by a quarter. Do not reset open loans, set a share price or issue funds.
- CheckCredit matches two 14-bead budgets with the same current quote, worker and forge. A basket moving from 12 to 15 leaves the mortgage unsigned. At 15 both weeks, six funds ore, wages and an ingot, followed by full loan service. A saver with eight draws eight early at a three-bead staple but waits at two. CheckHouseholds and CheckPost protect a working adult and child before helping a spouse. Recheck on a paired server with monetary and seasonal changes.
- Risks and Claims publishes only the dated threshold event with a market link. No savings data or invented store loss. The exporter, Worker and browser check use the day 17 alert, one hidden town, synthetic invalid filings and widths 320, 390 and 1320.

### District Harvest Receipts

- DistrictYields reports completed field and garden work via the optional Commons bridge. Use the same recorded item counts as the district tally and the active commodity tags. These are observations after replanting, never inventory. Unloaded estimates, delivery to a chest, a sale or spoilage cannot create another observation. A completed day closes at the next dawn. Compare only the same source on consecutive days. Incomplete and mixed receipts do not establish a loss. Pre-receipt saves need a fresh pair.
- CheckWorks distinguishes physical gardeners from physical farmers. CheckEffects exercises reload between jobs, 8 to 4 against 8 to 5, switched, mixed and absent sources. A trader delivers one existing grain future to a venture only on measured risk. The same case with abundant grain and no evidence expires. CheckFinance feeds the Worker both the actual event and separate freight loss. The public notice carries no field or worker identifier. Verify district item tags, late jobs around dawn, loaded and unloaded fields and Annal in paired play.

### Ticket Entry and Register Navigation

- Use the same value buttons and choice lists in every multi-field draft. The keypad rejects zero, overflow and the first disallowed amount. Apply cannot send a packet. Choosing a security shows its charter name and preferred status. Per-row goods sale uses the normal deliver ticket and the server’s whole-lot quote. CheckTicketInput exercises the available numeric fields across personal and corporate catalogues, corrections, preferred and common names, unchanged authority, sales and 512 entries over three heights. CheckDesk covers the separate signature.
- Verify in paired play that arrow navigation crosses row boundaries, Page Up, Page Down, Home, End, wheel and on-screen controls agree, and keypad cancellation restores draft and focus. Exercise a controller-mapped key press, mouse, resize and narration with the smallest supported GUI. Check split receipt page numbers, late replies, back navigation, changing role and two buyers on the last lot. Focused compilation and geometry checks cannot verify live rendering or input.

### Short Sales Under Pressure

- CheckSqueeze opens a loan and an actual sale against an independent funded bid. A separate player case combines two sellers at six and seven, eight in collateral and five in free cash. The lender gets two shares back. Reject inadequate free cash or depth before changing the book, the wrong holder and a second return. Buy to Cover executes existing orders in price and time order, never a fictional purchase. An owner’s own crossing ask blocks it.
- Two offline brokers sell at four against two index loans. When two shares are offered at eight, both return. With only one, the last trade raises the remaining margin to eight, the second borrower pays but cannot find a seller and defaults. The lender keeps the eight. Each broker loses five including the fee. A separate profitable cover pays actual commission and permits only the realised profit to leave as dividends.
- Report a matched result only for a paired full sale and full cover or forfeiture. Independent trades and supplies of existing shares keep their own receipts, with no invented cost basis. Check the private preview before a closing trade, persistence, market liquidity, the public roles and results for both sides, loss and absence of names. Paired play still needs fast order changes, withdrawal at the deadline and controller verification.

### Staffed Workshop Leases

- Use only the surveyed WORKSHOP parent count. Child types already contribute to it. Offer at most one evening per room, after ordinary shifts have picked their workers. Suppress hire on a closed road day or food shortage. Check a fresh bid, treasury less debt, operating reserves, material stock, plague pay, the remaining crew and active director. A player cap expires after seven days, is revocable and cannot survive a change of director at the close. No goods or coin are made by the lease itself.
- WorkshopOrders exposes the offset and count it actually staffed, because its normalised recipe amount is per available worker. RoomVerbs records only successful work. Run WorkshopCrewCheck with Commons resources on the classpath. The stamp mill should leave a miner free after a forecast or missing ore, and occupied after successful crushing. CheckHire verifies the second wage, stock, treasury receipts, refusal and restart, plus a dated public report with no crew names. Recheck the survey, loaded stations, UI and database staff in paired play.

### Corporate Control

- CheckControl starts with one staffed shift. A resident board buys the first three newly issued votes at five each and displaces the founder with three of five. The next shift needs fifteen for ore. It pays a two-bead wage and one toll and delivers an ingot. The same board with a smaller budget cannot fund the purchase and the smith stays idle. The resale case pays eight to the founder and leaves company cash alone.
- A prosperous merchant needs two profitable local opportunities, a suitable risk budget and no competing holding company. Each close, buy at most one whole controlling block from the front of the book. Refuse related offers, a distressed market or a loss-making target. For bank targets require actual loan service in the last week. A stale receipt fails. The newly controlled bank refuses an affiliated borrower's application. A change of parent officer voids unused mandates and restores the independent credit decision.
- Common shareholders keep their shares after an election. Boards have a single level to prevent circular authority. A player must explicitly seek control. The local report links both ways between current charters in a visible town. Missing, truncated and closed boards have no link. Probe the links by keyboard and pointer at 320, 390 and 1320 pixels. Exercise the paired signature and lost-authority paths in the release queue.

### Follow-Ups

Keep [#3820](https://github.com/cybersicilian/exilecraft/issues/3820) open. These are implementation and verification gates for the original brief.

- Exercise the paired release under [#3798](https://github.com/cybersicilian/exilecraft/issues/3798) when authorised. Prove NPC and player funding with a fresh and a migrated save, interrupted Annal round, replayed signature, character retirement, market-board and Ledger gestures, real daily export, hidden town and restart. Compare census, inventories and positions before and after. Preserve the release owner's queue.
- Bring hosted custody to parity only with authoritative acknowledged transfers. Test denied access, lost reply, rewind and catch-up. Validate full Annal absence catch-up beyond the Commons daily cap.
- Extend private charter operations beyond funded plant, shop counters, ore and restless dead writs and rented evening workshops to additional quest families and realm charters. Keep resident mutuals separate from existing house authority. Extend staffing beyond available local labour. Expand correspondent products.
- Verify one-use desk access in paired play. Add registered land mortgages, estate trustees, additional liquidation markets beyond funded equities, requested staples and local inventory sales. Check multi-town cascades beyond the local deposit chain and cross-market squeezes beyond the verified two-broker case.
- Broaden observations beyond commodity couriers, shortages and local closures to further realm events, labour, disease outbreaks, gross harvest receipts for database producers and unloaded districts, discoveries, technical change beyond mills, named shipwrecks and remote shipping, further espionage and prosecutions beyond sealed dispatch audits. Use actual event provenance for each. Extend the expedition levy ruling to quest evidence and add a hearing for prior claims. Verify construction, relief, political and trade feedback.
- Extend option and fund comparisons with longer performance series and linked cause reports. Keep all views discovery-filtered. Check controller and keyboard access through large paginated registers.
