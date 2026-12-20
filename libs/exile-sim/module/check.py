"""Holds a running module (./local.sh) to what #1755 asks of it: a world's history and sites, a season turned, a deed
that counts once, a rewind, and worlds no one else can see. The history must be the golden one, event by event. Then
the sim core's promises (#2327): the contract it publishes and speaks, and a season turned on the economy's towns. Then
the story's (#2437): plans, ties and the pace over the world's own history."""
import gzip, json, os, time, urllib.error, urllib.request

URL, DB = os.environ["EXILE_SIM_URL"], os.environ["EXILE_SIM_DB"]
GOLDEN = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../rules/tests/fixtures/featured_40.jsonl.gz")


class Caller:
    def __init__(self):
        self.token = None
        self.token = json.loads(self.send("/v1/identity", "")[1])["token"]

    def send(self, path, body):
        r = urllib.request.Request(URL + path, body.encode(), {"Content-Type": "application/json"})
        if self.token:
            r.add_header("Authorization", "Bearer " + self.token)
        try:
            with urllib.request.urlopen(r) as a:
                return a.status, a.read().decode()
        except urllib.error.HTTPError as e:
            return e.code, e.read().decode()

    def call(self, reducer, *args):
        return self.send(f"/v1/database/{DB}/call/{reducer}", json.dumps(args))

    def ok(self, reducer, *args):
        status, body = self.call(reducer, *args)
        assert status == 200, (reducer, status, body)

    def refused(self, reducer, *args):
        status, body = self.call(reducer, *args)
        assert status != 200, f"{reducer} was let through"
        return f"{status} {body}"

    def rows(self, view):
        status, body = self.send(f"/v1/database/{DB}/sql", f"SELECT * FROM {view}")
        assert status == 200, (view, status, body)
        a = json.loads(body)[0]
        names = [e["name"]["some"] for e in a["schema"]["elements"]]
        return [dict(zip(names, r)) for r in a["rows"]]


def timed(f, *args):
    t = time.time()
    out = f(*args)
    return out, (time.time() - t) * 1000


with gzip.open(GOLDEN, "rt") as f:
    start = json.loads(next(f))
    golden = [json.loads(line) for line in f]
spec = {"config": start["config"], "lands": start["world"]["lands"], "quotas": start["quotas"], "gap": 3,
        "turns": len(golden), "starfall": None}
a, b = Caller(), Caller()

# The contract with the game (docs/spacetime.md § The contract): one row, and `speak` refuses a game it does not serve.
contract = a.rows("sim_contract")
assert len(contract) == 1, contract
newest, oldest = contract[0]["contract"], contract[0]["oldest"]
systems = {s["name"]: s for s in json.loads(contract[0]["systems"])}
assert {"history", "realm", "seasons", "economy", "factory", "story"} <= systems.keys(), sorted(systems)
assert "turn" in systems["realm"]["calls"] and "econ_push" in systems["economy"]["calls"], systems
a.ok("speak", newest)
a.ok("speak", oldest)
assert "update the database" in a.refused("speak", newest + 1)
if oldest > 0:
    assert "update the game" in a.refused("speak", oldest - 1)
print(f"the contract: {newest}, serving games from {oldest}, {len(systems)} systems")

t = time.time()
a.ok("create_world", "wake", json.dumps(spec))
a.ok("create_world", "wake", json.dumps(spec))  # again: the one there is
print("made in slices, refused meanwhile:", a.refused("turn", a.rows("my_worlds")[0]["id"], 1, ""))
while (w := a.rows("my_worlds")[0])["turn"] < w["until"]:
    time.sleep(0.2)
wid, n = w["id"], w["turn"]
print(f"history: {n} seasons in {time.time() - t:.1f} s")
assert len(a.rows("my_worlds")) == 1
ledger, ms = timed(a.rows, "my_ledgers")
state = json.loads(ledger[0]["state"])
print(f"ledger: {len(ledger[0]['state']) // 1024} KB, {len(state['sites'])} sites, read in {ms:.0f} ms")
assert state["sites"] and state["turn"] == n
said = []
for at in range(1, n + 1, 400):
    a.ok("look", wid, at, min(at + 399, n))
    said += sorted(a.rows("my_seasons"), key=lambda s: s["turn"])
for s, g in zip(said, golden, strict=True):
    assert json.loads(s["events"]) == g["events"], f"turn {s['turn']} differs from the golden history"
print(f"the history is the golden one: {sum(len(g['events']) for g in golden)} events")

# A live season on the rules' stand-in towns, then on reported ones, with orders from players.
view = json.loads(ledger[0]["view"])
report = json.dumps({"towns": view["towns"], "ties": view["ties"], "shocks": []})
order = json.dumps({"@type": "PlayerOrder", "house": state["houses"][0]["id"], "kind": "HOLD_PEACE", "target": 0})
_, ms = timed(a.ok, "turn", wid, n + 1, "")
first = a.rows("my_seasons")
assert [s["turn"] for s in first] == [n + 1]
print(f"a season: {ms:.0f} ms, {len(json.loads(first[0]['events']))} events")
a.ok("turn", wid, n + 1, "")  # the answer was lost, so it is sent again
assert a.rows("my_worlds")[0]["turn"] == n + 1 and a.rows("my_seasons") == first
print("out of order:", a.refused("turn", wid, n + 5, ""))

a.ok("do_deed", wid, "deed-1", order)
a.ok("do_deed", wid, "deed-1", order)
print("a bad deed:", a.refused("do_deed", wid, "deed-2", "{}"))
a.ok("turn", wid, n + 2, report)
second = a.rows("my_seasons")
a.ok("do_deed", wid, "deed-1", order)  # already counted, seasons ago

# An older save opens, and the same seasons turn out the same.
a.ok("open", wid, n + 1)
assert a.rows("my_worlds")[0]["turn"] == n + 1 and a.rows("my_seasons") == []
a.ok("do_deed", wid, "deed-1", order)
a.ok("turn", wid, n + 2, report)
assert a.rows("my_seasons")[0]["events"] == second[0]["events"]
for k in range(3, 13):
    a.ok("turn", wid, n + k, "")
a.ok("do_deed", wid, "deed-1", order)  # retry after the eight-turn rewind window
a.ok("turn", wid, n + 13, "")
late_retry = a.rows("my_seasons")[0]["events"]
a.ok("open", wid, n + 12)
a.ok("turn", wid, n + 13, "")
assert a.rows("my_seasons")[0]["events"] == late_retry, "an old deed was applied again"
print("too old a save:", a.refused("open", wid, n))
print("a save ahead of the ledger:", a.refused("open", wid, n + 99))
a.ok("open", wid, n + 5)

# A season on the economy's towns (#1845): the sample economy's towns all stand in one land, and that land's seat then
# holds the economy's people. The land is one with no realm town when there is one (the seat is then the economy's
# own); otherwise the one whose seat differs most from the economy, so the check tells the two apart.
sample = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "view", "economy-sample.json")).read()
economy = json.loads(sample)
people = sum(t["population"] for t in economy["towns"])
towns = json.loads(a.rows("my_ledgers")[0]["view"])["towns"]
seats = {}
for t in towns:  # a land's seat is its largest town, the lowest id on a tie (`realm_towns::overlay`)
    s = seats.get(t["land"]["v"])
    if s is None or (t["population"], -t["id"]["v"]) > (s["population"], -s["id"]["v"]):
        seats[t["land"]["v"]] = t
land = min((l["id"]["v"] for l in spec["lands"]),
           key=lambda l: (l in seats, -abs(seats[l]["population"] - people) if l in seats else 0))
seat = seats[land]["id"]["v"] if land in seats else max(t["id"]["v"] for t in towns) + 1
a.ok("econ_push", "realm-economy", sample)
on_economy = json.dumps({"economy": "realm-economy", "lands": {t["id"]: land for t in economy["towns"]}})
a.ok("turn", wid, n + 6, on_economy)
assert a.rows("my_worlds")[0]["turn"] == n + 6
ours = [w["id"] for w in a.rows("econ_world") if w["name"] == "realm-economy"]
assert len(ours) == 1, ours
held = sum(t["population"] for t in a.rows("econ_town") if t["world"] == ours[0])
town = next((t for t in json.loads(a.rows("my_ledgers")[0]["view"])["towns"] if t["id"]["v"] == seat), None)
assert town is not None, f"land {land}'s seat {seat} is not in the view after the season (sacked?)"
# The season moves the seat a little after the overlay (growth, its dead, a flood), and the economy bears the same.
assert abs(town["population"] - held) <= 3 + held // 10, (town, held)
print(f"a season on the economy: land {land}'s seat {seat} holds {town['population']} (the economy's towns: {held})")

# The story (#2437): the world's plan and a character's, a questline told and ended, and a place's pace.
me = "00000000-0000-0000-0000-000000001756"
a.ok("story_plan", wid, "")
a.ok("story_plan", wid, me)
plans = {p["player"]: json.loads(p["plan"]) for p in a.rows("my_story_plans")}
assert set(plans) == {"", me} and plans[""]["questlines"], sorted(plans)
q = next(q for q in plans[me]["questlines"] if q["endings"])
a.ok("story_told", wid, me, q["id"])
a.ok("story_end", wid, me, q["id"], q["endings"][0]["key"])
print("an ending the questline lacks:", a.refused("story_end", wid, me, q["id"], "story.no.such.end"))
print("ties without a character:", a.refused("story_end", wid, "", q["id"], q["endings"][0]["key"]))
told = {t["player"]: json.loads(t["told"]) for t in a.rows("my_story_ties")}
assert told[me][0]["questline"] == q["id"] and told[""][0]["questline"] == q["id"], told
a.ok("story_pace", wid, json.dumps([{"place": "town:1", "heard": {"@type": "Seen", "day": 1}},
                                    {"place": "town:1", "heard": {"@type": "Blow", "blow": "RAID", "id": "r1"}}]))
tension = a.rows("my_story_tensions")
assert len(tension) == 1 and not tension[0]["rested"], tension
print(f"the story: {len(plans['']['questlines'])} questlines for the world, {len(plans[me]['questlines'])} for one")

# Someone else sees nothing and changes nothing.
assert b.rows("my_worlds") == b.rows("my_ledgers") == b.rows("my_seasons") == []
assert b.rows("my_story_plans") == b.rows("my_story_ties") == b.rows("my_story_tensions") == []
for reducer, *args in [("turn", wid, n + 6, ""), ("open", wid, n), ("look", wid, 1, 2), ("do_deed", wid, "x", order)]:
    assert "no such world" in b.refused(reducer, *args)
print("a slice from outside:", b.refused("run_slice", {"id": 0, "scheduled_at": {"Time": 0}, "world": wid})[:90])
for table in ["world", "ground", "ledger", "season", "deed", "slice", "story_plans", "story_ties", "story_tensions"]:
    status, body = b.send(f"/v1/database/{DB}/sql", f"SELECT * FROM {table}")
    assert status != 200, f"{table} is readable"
b.ok("create_world", "wake", json.dumps(spec))  # the same name is another world
assert b.rows("my_worlds")[0]["id"] != wid and len(a.rows("my_worlds")) == 1
print("a second identity sees only its own world")

# The gate (#1773): once a key is set, only an identity that shows it may make worlds.
c, d = Caller(), Caller()
assert "16 characters" in c.refused("set_gate", "short")
c.ok("set_gate", "a-test-key-of-some-length")
assert "someone else" in d.refused("set_gate", "d-wants-the-gate-for-itself")
assert "not admitted" in d.refused("create_world", "gated", json.dumps(spec))
assert "wrong key" in d.refused("admit", "not-the-key-at-all")
d.ok("admit", "a-test-key-of-some-length")
d.ok("create_world", "gated", json.dumps(spec))
assert any(w["name"] == "gated" for w in d.rows("my_worlds"))
print("the gate: refused without the key, let in with it")

# The economy lives in the same database (one per server) and its new worlds pass the same gate.
name = json.loads(sample)["world"]
e = Caller()
assert "not admitted" in e.refused("econ_push", name, sample)
e.ok("admit", "a-test-key-of-some-length")
e.ok("econ_push", name, sample)
e.ok("econ_beat", name, 1000)
print("the economy: a new world refused without the key, pushed and beaten with it")

# A trade with a station-step file works its acts (#2155): the smith's file makes ingots from ore at a forge and anvil.
doc = json.loads(sample)
doc["world"] = "steps"
doc["items"] = {"minecraft:raw_iron": "ore", "minecraft:iron_ingot": "ingots"}
doc["processes"] = [{
    "family": "smithy", "skill": "exile_core:smithing", "station": "#exile_core:workroom/smithy", "tier": 1,
    "product": {"item": "minecraft:iron_ingot", "count": 2},
    "steps": [
        {"id": "heat", "action": "fire", "part": "forge", "ticks": 60, "inputs": [{"item": "minecraft:raw_iron", "count": 2}]},
        {"id": "draw", "action": "strike", "part": "anvil", "ticks": 10, "repeat": 4, "tool": "#c:tools/hammer"},
        {"id": "take", "action": "take", "part": "anvil", "ticks": 20, "outputs": [{"item": "minecraft:iron_ingot", "count": 2}]}],
}]
e.ok("econ_push", "steps", json.dumps(doc))
procs = [p for p in e.rows("econ_process") if p["trade"] == "smith"]
assert len(procs) == 1, procs
acts = json.loads(procs[-1]["acts"])
assert [a["action"] for a in acts] == ["fire", "strike", "strike", "strike", "strike", "take"], acts
assert acts[0]["inputs"] == {"ore": 2.0} and acts[-1]["outputs"] == {"ingots": 2.0}, acts
print("station steps: the smith's step file laid out as acts for the simulation")

# With nobody driving turns, the economy scheduler must advance the realm on its own (#2322, #3634).
# Each season lasts 42 days. Put the calendar at the start of the season after the last manual turn.
now = next(row["time"] for row in a.rows("econ_world") if row["id"] == ours[0])
target = n + 7
clock = {"reckoning": {"months": 12, "days_per_month": 14, "year_of_day_zero": 1},
         "before": 0, "offset": target * 42 - now // 24000}
a.ok("realm_clock", wid, json.dumps(clock), on_economy)
try:
    deadline = time.monotonic() + 45
    while a.rows("my_worlds")[0]["turn"] < target:
        assert time.monotonic() < deadline, f"the economy never turned realm {wid} to {target}"
        time.sleep(0.25)
    a.ok("look", wid, target, target)
    assert [row["turn"] for row in a.rows("my_seasons")] == [target]
    print(f"realm clock: the economy turned season {target} without a player")
finally:
    a.ok("realm_clock", wid, "", "")
