import json, os, re
IDX = json.load(open("/home/user/content-index/twilightforest-1.21.1-4.8.3345-universal.json"))
R = IDX["recipes"]
DP = "/home/user/friendsgiving-mc-27/datapacks/exile-progression/data/twilightforest/recipe"
FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}
cut = []
for rid in sorted(R):
    p = rid.split(":", 1)[1]
    if not rid.startswith("twilightforest:"):
        continue
    if (p.startswith("equipment/") and "travellers_" not in p) or p in ("uncrafting_table", "copper_ingot_to_nuggets", "copper_nuggets_to_ingot", "rope", "carminite_reactor") \
       or p.startswith("charm_of_") or re.match(r"material/(smelted|blasted)_(copper|gold|iron)_nugget$", p) or re.search(r"/auto_repair_modifier", p):
        cut.append(p)
for p in cut:
    f = os.path.join(DP, p + ".json"); os.makedirs(os.path.dirname(f), exist_ok=True)
    json.dump(FALSE, open(f, "w"), indent=2)
# rewrites
def write(p, obj):
    f = os.path.join(DP, p + ".json"); os.makedirs(os.path.dirname(f), exist_ok=True); json.dump(obj, open(f, "w"), indent=2)
r = json.loads(json.dumps(R["twilightforest:material/raw_ironwood"]))
r["ingredients"] = [{"item": "twilightforest:liveroot"}, {"tag": "c:raw_materials/iron"}, {"tag": "c:nuggets/gold"}]
write("material/raw_ironwood", r)
r = json.loads(json.dumps(R["twilightforest:mason_jar"]))
r["key"]["G"] = {"tag": "c:glass_blocks/colorless"}
write("mason_jar", r)
print(len(cut), "removed:", cut)
