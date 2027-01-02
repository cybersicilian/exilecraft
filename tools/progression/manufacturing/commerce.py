"""Check shipped item identities, real trades, working bills, prices and development gates together."""
from __future__ import annotations

from collections import defaultdict
from dataclasses import dataclass
from math import ceil
import json
from check_workshops import ledger_acts
from pathlib import Path

from repo_paths import REPO
from .families import FAMILIES

DATA = Path("mods/exile-commons/src/main/resources/data/exile_commons")
EN = DATA.parents[1] / "assets/exile_commons/lang/en_us.json"
TIERS = ["hamlet", "village", "town", "city"]


@dataclass
class Economy:
    goods: dict
    jobs: dict
    orders: dict
    items: dict
    names: dict
    absent: frozenset[str] = frozenset()

    @classmethod
    def read(cls, root=Path(REPO), present=None):
        # A local item model is the source proxy. A server consults the live item registry.
        def model(item):
            ns, name = item.split(":")
            return (root / "mods" / ns.replace("_", "-") / "src/main/resources/assets" / ns
                    / "models/item" / (name + ".json")).is_file()
        disabled = set()
        present = present or model
        goods, jobs, orders, items = {}, {}, {}, {}
        for path in sorted((root / DATA / "exile/economy").glob("*.json")):
            doc = json.loads(path.read_text())
            if not all(present(item) for item in doc.get("requires_items", ())):
                disabled.update(doc.get("commodities", {}))
                continue
            goods.update(doc.get("commodities", {}))
            jobs.update(doc.get("professions", {}))
            orders.update(doc.get("workshops", {}))
        for key, row in goods.items():
            namespace, name = row["tag"].split(":")
            tag = root / DATA.parent / namespace / "tags/item" / (name + ".json")
            items[key] = [x if isinstance(x, str) else x["id"] for x in json.loads(tag.read_text())["values"]]
        return cls(goods, jobs, orders, items, json.loads((root / EN).read_text()), frozenset(disabled - goods.keys()))

    def bills(self):
        for trade, job in self.jobs.items():
            yield trade, job["product"], 1, job["inputs"]
        for good, offer in self.orders.items():
            if "make" in offer:
                m = offer["make"]
                yield m["trade"], good, m["units"], m["from"]

    def paths(self):
        """Least fixed point. A strongly connected group cannot seed itself with its own outputs."""
        available = set()
        while True:
            more = {good for _, good, _, inputs in self.bills() if available.issuperset(inputs)}
            if not more - available:
                return available
            available.update(more)

    def check(self, inventory=None):
        problems = []
        owned = defaultdict(set)
        for key, items in self.items.items():
            for item in items:
                owned[item].add(key)
        required = {k for family in FAMILIES.values() for k in family.orders} - self.absent
        # Kitchen orders use food recipes outside the hand/powered manufacturing families.
        required.update(("bone_broth", "baked_cod_stew", "cabbage_rolls", "apple_pie_slice"))
        available = self.paths()
        growers = defaultdict(set)
        for trade, good, units, inputs in self.bills():
            growers[good].add(trade)
            # A fraction left after household use still occupies one slot on a whole-piece bid.
            for item, amount in inputs.items():
                limit = self.goods[item].get("order_size", 0)
                if limit and limit <= ceil(amount):
                    problems.append(f"{good} needs room for {ceil(amount)} whole {item} plus fractional stock")
            if good not in required:
                continue
            if trade not in self.jobs or not self.jobs[trade]["work_room"]:
                problems.append(f"{good} has no workplace for {trade}")
            if not (1 <= units <= 64) or any(n <= 0 for n in inputs.values()):
                problems.append(f"{good} invalid bill {inputs} for {units}")
            c = self.goods[good]
            make = self.orders.get(good, {}).get("make")
            if make is not None:
                if not inputs and not make.get("gather"):
                    problems.append(f"{good} would be made without materials")
                cost = sum(n * self.goods[i]["base_value"] for i, n in inputs.items())
                if cost >= units * c["base_value"]:
                    problems.append(f"{good} intake {cost:g} exceeds or equals batch value {units * c['base_value']}")
                if c.get("order_size", 0) < units:
                    problems.append(f"{good} order cannot buy a full batch")
                for i in inputs:
                    stock = self.goods[i]
                    if stock.get("min_act", 0) > c.get("min_act", 0) or TIERS.index(stock["min_tier"]) > TIERS.index(c["min_tier"]):
                        problems.append(f"{good} opens before {i}")
        explicit = ledger_acts() if inventory is not None else {}
        for good in sorted(required):
            if good not in available or not growers[good]:
                problems.append(f"{good} has no complete upstream chain from labour")
            c = self.goods[good]
            if not self.names.get("exile_commons.good." + good):
                problems.append(f"{good} has no display name")
            if good not in self.orders:
                if good not in ("ore",):
                    problems.append(f"{good} missing market line")
                continue
            row = self.orders[good]
            customers = set(row.get("buyers", ()))
            if not customers or (customers | set(row.get("sellers", ()))) - self.jobs.keys():
                problems.append(f"{good} has missing or unknown customers or suppliers")
            if "make" not in row:
                continue
            if not row.get("outlets"):
                problems.append(f"{good} has no merchant line")
            if not c.get("order_size") or not 0 < c["daily_use"] < 1:
                problems.append(f"{good} no funded order or consumption")
            items = self.items[good]
            # Only a gathered good can accept several identities. Fabrication has one output.
            gather = row["make"].get("gather") and not row["make"]["from"]
            if not items or (len(items) != 1 and not gather) or len(set(items)) != len(items) \
                    or any(item.startswith("#") for item in items):
                problems.append(f"{good} mixes workshop products")
                continue
            for i, item in enumerate(items):
                if owned[item] != {good}:
                    problems.append(f"{item} can be sold as {owned[item]}")
                if inventory is None:
                    continue
                pack = inventory.pack
                # A recipe or a registration can establish an identity in the static model.
                if item not in pack.items and item not in inventory.after:
                    problems.append(f"{good} item {item} has no source registration or recipe")
                if item in pack.cut or item in pack.merged:
                    problems.append(f"{good} trades retired {item}")
                # A retag of e.g. an acidifier is not a new act for redstone itself.
                last = pack.last.get(item, {})
                placed = explicit.get(item, last.get("act", "") if not last.get("item", "").startswith("#") else "")
                if str(placed).isdigit() and int(placed) > c.get("min_act", 0):
                    # TownShop supplies the first live product. Later alternatives must be date-gated
                    # on their own as well as individually registered and exclusive to this commodity.
                    dated = inventory.tags.items(f"exile_commons:stock/act_{placed}")
                    if i == 0 or item not in dated:
                        problems.append(f"{good} sold before {item} opens in Act {placed}")
                other = [k for k, row in self.goods.items() if k != good and item in inventory.tags.items(row["tag"])]
                if other:
                    problems.append(f"{item} also maps to {other} after tag expansion")
        extra = set(self.goods) - required
        for good in sorted(extra & self.orders.keys()):
            if "make" in self.orders[good]:
                problems.append(f"{good} is absent from the family matrix")
        return problems
