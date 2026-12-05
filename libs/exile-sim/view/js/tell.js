// One line for each kind of event, with every name a link. A kind with no line of its own lists its figures.

import { words } from './names.js';

const LINES = {
  ArtifactMade: (e, n) => `${n.ref(e.artifact.maker.v)} had a ${n.ref(e.artifact.id.v)} made for a ${words(e.occasion)}`,
  ArtifactMoved: (e, n) => `The ${n.ref(e.artifact.v)} ${e.to ? `went to ${n.ref(e.to.v)}` : 'was lost'} (${words(e.how)})`,
  BeastRaided: (e, n) => `${n.ref(e.beast.v)} raided ${e.wronged ? n.ref(e.wronged.v) : 'a town'}, ${e.dead} dead`,
  BeastSlain: (e, n) => `${n.ref(e.hero.v)} slew ${n.ref(e.beast.v)}`,
  BeastWoke: (e, n) => `${n.ref(e.beast.id.v)} woke`,
  ClaimGained: (e, n) => `${n.ref(e.claim.house.v)} claims the ${n.ref(e.claim.on.v)} by ${words(e.claim.kind)}`,
  ClaimLapsed: (e, n) => `${n.ref(e.house.v)}'s claim by ${words(e.kind)} on the ${n.ref(e.on.v)} lapsed`,
  Contested: (e, n) => `${n.ref(e.claimant.v)} contests ${n.ref(e.heir.v)} for the ${n.ref(e.holding.v)}`,
  DemandGranted: (e, n) => `${n.ref(e.liege.v)} granted ${list(e.members, n)} their demand`,
  DemandRefused: (e, n) => `${n.ref(e.liege.v)} refused ${list(e.members, n)} their demand`,
  Dissolved: (e, n) => `The ${n.ref(e.holding.v)} was dissolved`,
  Drifted: (e) => `Opinions drifted in ${e.holdings.length} holdings`,
  Elevated: (e, n) => `The ${n.ref((e.created?.id ?? e.holding).v)} was ${e.created ? 'created' : 'raised'}`,
  EpithetEarned: (e, n) => `${n.ref(e.person.v, n.given(e.person.v))} was called ${words(e.epithet.replace(/^epithet\./, ''))}`,
  FactionFormed: (e, n) => `${list(e.members, n)} banded against ${n.ref(e.liege.v)} (${words(e.tag)})`,
  GrudgeFaded: (e, n) => `A grudge faded: ${figures(e, n)}`,
  GrudgeSettled: (e, n) => `A grudge was settled: ${figures(e, n)}`,
  GrudgeSworn: (e, n) => `${n.ref(e.grudge.holder.v)} swore a grudge against ${n.ref(e.grudge.against.v)} (${words(e.grudge.tag)})`,
  HamletFounded: (e, n) => `A hamlet was founded at ${n.landRef(e.land.v)}`,
  HeirSucceeded: (e, n) => `${n.ref(e.heir.v)} succeeded ${n.ref(e.from.v)} in the ${n.ref(e.holding.v)}`,
  HoldingChangedHands: (e, n) => `The ${n.ref(e.holding.v)} passed to ${e.holder ? n.ref(e.holder.v) : 'no one'} (${words(e.why)})`,
  HouseEnded: (e, n) => `House ${n.ref(e.house.v)} ended`,
  HouseRaised: (e, n) => `House ${n.ref(e.house.id.v)} was raised`,
  Married: (e, n) => `${n.ref(e.a.v)} married ${n.ref(e.b.v)}`,
  PactBroken: (e, n) => `${n.ref(e.breaker.v)} broke its ${words(e.kind)} with ${n.ref(e.other.v)}`,
  PactMade: (e, n) => `${n.ref(e.pact.a.v)} and ${n.ref(e.pact.b.v)} made ${an(words(e.pact.kind))}`,
  PeaceMade: (e, n) => `Peace: ${n.ref(e.war.v)}, ${e.winner === 'NONE' ? 'neither won' : `the ${words(e.winner)} won`}`
    + (e.terms.length ? ` (${e.terms.map(words).join(', ')})` : ''),
  PersonBorn: (e, n) => `${n.ref(e.person.id.v)} was born to ${n.ref(e.person.house.v)}`,
  PersonDied: (e, n) => `${n.ref(e.person.v)} died of ${words(e.death)}`,
  PlotAbandoned: (e, n) => `A plot was dropped: ${figures(e, n)}`,
  PlotFound: (e, n) => `A plot was found out (${words(e.how)}): ${figures(e, n)}`,
  PlotHatched: (e, n) => `${n.ref(e.plot.plotter.v)} plots ${words(e.plot.kind)}`
    + `${e.plot.victim ? ` of ${n.ref(e.plot.victim.v)}` : ''} by ${words(e.plot.method)}`,
  PlotSigned: (e, n) => `A sign of a plot (${words(e.sign)}): ${figures(e, n)}`,
  PlotStruck: (e, n) => `A plot struck: ${figures(e, n)}`,
  Revolted: (e, n) => `${n.ref(e.rebel.v)} revolted from ${e.oldLiege ? n.ref(e.oldLiege.v) : 'its liege'}`,
  SiegeRaised: (e, n) => `A siege was raised: ${figures(e, n)}`,
  SiegeSettled: (e, n) => `A siege ended, ${words(e.outcome)}, ${e.dead} dead: ${figures(e, n)}`,
  SiteFell: (e, n) => `The ${n.ref(e.site.v)} was ${words(e.how)}`,
  SiteMade: (e, n) => `The ${n.ref(e.site.id.v)} was made`,
  SiteRenamed: (e, n) => `The ${n.ref(e.site.v)} took a ${words(e.name.people.v)} name`,
  SworeFealty: (e, n) => `The ${n.ref(e.vassal.v)} swore fealty to the ${n.ref(e.liege.v)}`,
  TitheMoved: (e, n) => `${e.copper} copper of tithe: ${figures(e, n)}`,
  TitleSplit: (e, n) => `The ${n.ref(e.holding.v)} was split off to ${n.ref(e.heir.v)}`,
  Usurped: (e, n) => `The ${n.ref(e.title.id.v)} was usurped: ${figures(e, n)}`,
  Witnessed: (e, n) => `${n.ref(e.witness.v)} bore witness: ${n.ref(e.war.v)}`,
  WarDeclared: (e, n) => `${n.ref(e.war.attacker.v)} made war on ${n.ref(e.war.defender.v)}`
    + `${e.war.goal ? ` for the ${n.ref(e.war.goal.v)}` : ''} (${words(e.war.casus)})`,
};

const an = (s) => `${/^[aeiou]/.test(s) ? 'an' : 'a'} ${s}`;
const list = (ids, n) => ids.map((i) => n.ref(i.v)).join(', ');
const figures = (e, n) => e.head.figures.filter((f) => n.get(f)).map((f) => n.ref(f)).join(', ');

export function tell(e, n) {
  const line = LINES[e['@type']];
  const html = line ? line(e, n) : `${words(e['@type'].replace(/([a-z])([A-Z])/g, '$1 $2'))}: ${figures(e, n)}`;
  return html.replace(/^((?:<[^>]+>)*)([a-z])/, (_, tags, c) => tags + c.toUpperCase());
}
