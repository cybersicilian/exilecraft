# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 98 files (120+/493- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/nature/nature_datapack.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import json, os
ROOT=os.path.join(os.path.dirname(os.path.abspath(__file__)),"../../../../datapacks/exile-progression/data")
n={"files":0}
def w(path,obj):
    p=os.path.join(ROOT,path); os.makedirs(os.path.dirname(p),exist_ok=True)
    with open(p,"w") as f: json.dump(obj,f,indent=2); f.write("\n")
    n["files"]+=1
OFF={"neoforge:conditions":[{"type":"neoforge:false"}]}
CB="complicated_bees"
idx=json.load(open(_IDX + "/complicated_bees-1.21.1-3.6.2.json"))
recipes=idx["recipes"]
# ---- removals
remove=["centrifuge","furnace_generator","honey_generator","candle","patchouli_book",
        "apiarist_boots","apiarist_chestplate","apiarist_helmet","apiarist_leggings"]
remove+=[k.split(":")[1] for k in recipes if k.startswith(CB+":gyrofuge_")]
# wave 3 consolidation: pearl shards fold into the comb pressing, woven mesh into the silky upgrade, the waxed and
# honeyed frames (production tiers of the frame) merge into the frame, the honeyed stick into the waxed stick
remove+=["shard_to_pearl","woven_mesh","waxed_frame","honeyed_frame","honeyed_stick"]
remove+=[k.split(":")[1] for k in recipes if k.startswith(CB+":centrifuge/")]
remove+=[k.split(":")[1] for k in recipes if k.startswith(CB+":honey_generator/")]
remove+=[k.split(":")[1] for k in recipes if k.startswith(CB+":mutation/metallic/") or k.startswith(CB+":mutation/mineral/")]
for r in remove:
    assert CB+":"+r in recipes, r
    w(f"{CB}/recipe/{r}.json",OFF)
# #804: the Breeder's Loupe reads genes with no analyzer and no honey, so the analyzer's fuel tag is emptied
w(f"{CB}/tags/item/analyzer_fuel.json",{"replace":True,"values":[]})
# first-join Patchouli book
w(f"{CB}/loot_table/grant_book_on_first.json",{"type":"minecraft:advancement_reward","pools":[]})
# ---- comb pressing on Create (same chances as the old centrifuge; ore combs give wax and honey only)
def comb(t): return {"type":"neoforge:components","items":"complicated_bees:comb","components":{"complicated_bees:comb_type":"complicated_bees:"+t}}
ore={"amethyst","coal","copper","diamond","emerald","glowstone","gold","iron","lapis","netherite","quartz","redstone"}
for k,v in recipes.items():
    if not k.startswith(CB+":centrifuge/"): continue
    name=k.split("/")[-1]
    if name=="bottle_to_droplet": continue   # Create drains honey bottles already
    outs=[]
    for o in v["outputs"]:
        if o["item"]=="complicated_bees:pearl_shard":   # wave 3: four shards made a pearl; press straight to the pearl
            outs.append({"id":"minecraft:ender_pearl","chance":round(o.get("chance",1)/4,4)}); continue
        if not o["item"].startswith(CB+":") and name.replace("_comb","") in ore: continue
        e={"id":o["item"]}
        if o.get("count",1)!=1: e["count"]=o["count"]
        if o.get("chance",1)<1: e["chance"]=o["chance"]
        outs.append(e)
    ing=v["input"]
    w(f"{CB}/recipe/pressing/{name}.json",{"type":"create:pressing","ingredients":[ing],"results":outs})
# ---- recipe rewrites to pack tags
T=lambda t:{"tag":t}; I=lambda i:{"item":i}
def shaped(name,pattern,key,result,count=1,cat="misc"):
    assert CB+":"+name in recipes, name
    w(f"{CB}/recipe/{name}.json",{"type":"minecraft:crafting_shaped","category":cat,"pattern":pattern,"key":key,"result":{"id":result,"count":count}})
# R9: the apiary window is Shardglass (Act 2) and the mutator's catalyst seat is Resonium (Act 3); materials writes
# these tags with the planned Core ids plus a stand-in that exists today.
def swap(name,key_now,key_r9,tag,pattern):
    """Two files, exactly one active: the R9 recipe once materials' tag has an item, the stand-in until then."""
    res={"id":"complicated_bees:"+name,"count":1}
    empty={"type":"neoforge:tag_empty","tag":tag}
    w(f"{CB}/recipe/{name}.json",{"neoforge:conditions":[empty],"type":"minecraft:crafting_shaped","category":"misc","pattern":pattern,"key":key_now,"result":res})
    w(f"{CB}/recipe/{name}_r9.json",{"neoforge:conditions":[{"type":"neoforge:not","value":empty}],"type":"minecraft:crafting_shaped","category":"misc","pattern":pattern,"key":key_r9,"result":res})
AP={"P":T("minecraft:planks"),"R":I("exile_frontier:royal_comb"),"C":T("complicated_bees:comb")}  # #806: the Royal Comb took the silver stand-in's place
swap("apiary",{**AP,"G":T("c:glass_panes")},{**AP,"G":T("c:gems/shardglass")},"c:gems/shardglass",["PGP","CRC","PPP"])
shaped("microscope",[" GI"," GI","SSS"],{"G":T("c:glass_panes"),"I":T("c:ingots/brass"),"S":T("c:ingots/silver")},"complicated_bees:microscope")
shaped("apid_library",["IGI","PWP","III"],{"I":T("c:ingots/silver"),"G":T("c:glass_panes"),"P":I("complicated_bees:propolis"),"W":I("complicated_bees:wax_block")},"complicated_bees:apid_library")
shaped("bee_sorter",["WIW","PCP","WDW"],{"W":I("complicated_bees:honeyed_planks"),"I":T("c:ingots/bronze"),"P":I("complicated_bees:propolis"),"C":T("c:plates/brass"),"D":T("c:plates/bronze")},"complicated_bees:bee_sorter")
shaped("silky_upgrade",["PRP","RBR","PRP"],{"P":I("complicated_bees:propolis"),"R":I("complicated_bees:silk_wisp"),"B":I("complicated_bees:basic_upgrade")},"complicated_bees:silky_upgrade")
shaped("soothing_frame",["OOO","OXO","OOO"],{"O":I("complicated_bees:waxed_stick"),"X":I("complicated_bees:royal_jelly")},"complicated_bees:soothing_frame")
M=I("complicated_bees:mellarium_panel"); BASE=I("complicated_bees:mellarium_base")
shaped("mellarium_energy_cell",["#C#","RAR","#R#"],{"#":M,"A":BASE,"C":T("c:wires/copper"),"R":T("c:ingots/bronze")},"complicated_bees:mellarium_energy_cell")
shaped("mellarium_frame_housing_1",["###","CAC","###"],{"#":M,"A":BASE,"C":T("c:ingots/bronze")},"complicated_bees:mellarium_frame_housing_1")
shaped("mellarium_frame_housing_2",["###","GAG","###"],{"#":M,"A":I("complicated_bees:mellarium_frame_housing_1"),"G":T("c:ingots/steel")},"complicated_bees:mellarium_frame_housing_2")
shaped("mellarium_frame_housing_3",["#N#","#A#","###"],{"#":M,"A":I("complicated_bees:mellarium_frame_housing_2"),"N":T("c:ingots/cobalt")},"complicated_bees:mellarium_frame_housing_3")
shaped("mellarium_hydroregulator",[" N ","#A#"],{"#":T("c:glass_blocks"),"A":BASE,"N":T("c:ingots/bronze")},"complicated_bees:mellarium_hydroregulator")
MU={"#":T("c:ingots/bronze"),"A":BASE}
swap("mellarium_mutator",{**MU,"E":T("c:ingots/amethyst_bronze")},{**MU,"E":T("c:dusts/resonium")},"c:dusts/resonium",["#E#","#A#"])
shaped("mellarium_output_hatch",["#C#","BAB","#H#"],{"#":M,"A":BASE,"B":T("c:ingots/brass"),"C":T("c:chests"),"H":T("c:plates/brass")},"complicated_bees:mellarium_output_hatch")
shaped("mellarium_rain_shield",[" H ","NAN","###"],{"#":T("c:ingots/bronze"),"A":BASE,"H":T("c:plates/bronze"),"N":T("c:glass_panes")},"complicated_bees:mellarium_rain_shield")
shaped("mellarium_skybox",["#L#","GAG","#D#"],{"#":M,"A":BASE,"L":T("c:glass_blocks"),"G":T("c:ingots/bronze"),"D":T("c:plates/brass")},"complicated_bees:mellarium_skybox")
shaped("mellarium_temp_unit",["I#I","#A#","I#I"],{"#":T("c:plates/copper"),"A":BASE,"I":T("c:ingots/bronze")},"complicated_bees:mellarium_temp_unit")
shaped("mellarium_temporal_simulator",["#C#","GAG","#T#"],{"#":M,"A":BASE,"C":I("minecraft:clock"),"G":T("c:ingots/steel"),"T":T("c:plates/steel")},"complicated_bees:mellarium_temporal_simulator")
# ---- worldgen: nests that were whole non-dynamic trees become ground nests of the same species
wg=idx["worldgen"]
for k,v in wg.items():
    if "configured_feature/" in k and v.get("type")=="minecraft:tree" and "biomesoplenty" not in k and "biomeswevegone" not in k:
        sp=next(d["species"] for d in v["config"]["decorators"] if d.get("type")=="complicated_bees:bee_nest_decorator")
        path=k.split("configured_feature/")[1]
        obj={"type":"complicated_bees:complicated_bee_nest","config":{"species":sp}}
        if "neoforge:conditions" in v: obj={"neoforge:conditions":v["neoforge:conditions"],**obj}
        w(f"{CB}/worldgen/configured_feature/{path}.json",obj)

# ---- Serene Seasons crop fertility (every crop in the pack, required:false so a missing mod never breaks the tag)
SS="sereneseasons"
def opt(ids): return [{"id":i,"required":False} for i in ids]
blocks={
 "spring":["#culturaldelights:seasons/spring_crops","autumnity:maple_sapling","autumnity:red_maple_sapling","autumnity:orange_maple_sapling","autumnity:yellow_maple_sapling","farmersdelight:cabbages","farmersdelight:wild_cabbages","farmersdelight:onions","farmersdelight:wild_onions","farmersdelight:wild_carrots","farmersdelight:wild_potatoes",
           "supplementaries:flax","supplementaries:wild_flax","create_stats:strawberry_crop","garnished:bok_choy_plant","exile_wilderness:redwood_sapling",
           "garnished:nut_sapling","garnished:almond_sapling","garnished:cashew_sapling","garnished:chestnut_sapling","garnished:hazelnut_sapling","garnished:macadamia_sapling",
           "garnished:peanut_sapling","garnished:pecan_sapling","garnished:pistachio_sapling","garnished:walnut_sapling",
           "quark:blue_blossom_sapling","quark:lavender_blossom_sapling","quark:orange_blossom_sapling","quark:red_blossom_sapling","quark:yellow_blossom_sapling"],
 "summer":["#culturaldelights:seasons/summer_crops","autumnity:foul_berry_bush","autumnity:tall_foul_berry_bush","farmersdelight:tomatoes","farmersdelight:budding_tomatoes","farmersdelight:tomatoes_on_rope","farmersdelight:wild_tomatoes","farmersdelight:onions","farmersdelight:wild_onions",
           "farmersdelight:rice","farmersdelight:rice_panicles","farmersdelight:wild_rice","supplementaries:rope_tomatoes","supplementaries:stick_tomatoes",
           "supplementaries:flax","supplementaries:wild_flax","createcafe:cassava_crop","createcafe:coffee_crop","create_stats:strawberry_crop","create_stats:blueberry_bush",
           "createbb:ephedra_crop_block","createmadlab:ergot_infested_wheat"],
 "autumn":["#culturaldelights:seasons/autumn_crops","autumnity:maple_sapling","autumnity:red_maple_sapling","autumnity:orange_maple_sapling","autumnity:yellow_maple_sapling","autumnity:foul_berry_bush","autumnity:tall_foul_berry_bush","farmersdelight:cabbages","farmersdelight:wild_cabbages","farmersdelight:onions","farmersdelight:wild_onions","farmersdelight:wild_carrots","farmersdelight:wild_beetroots",
           "createcafe:coffee_crop","create_stats:blueberry_bush","createmadlab:ergot_infested_wheat","garnished:bok_choy_plant","exile_wilderness:redwood_sapling",
           "garnished:nut_sapling","garnished:almond_sapling","garnished:cashew_sapling","garnished:chestnut_sapling","garnished:hazelnut_sapling","garnished:macadamia_sapling",
           "garnished:peanut_sapling","garnished:pecan_sapling","garnished:pistachio_sapling","garnished:walnut_sapling"],
 "winter":["exile_wilderness:redwood_sapling"],
 "year_round":["farmersdelight:brown_mushroom_colony","farmersdelight:red_mushroom_colony","oritech:wither_crop_block","quark:ancient_sapling"],
}
items={
 "spring":["#culturaldelights:seasons/spring_crops","autumnity:maple_sapling","autumnity:red_maple_sapling","autumnity:orange_maple_sapling","autumnity:yellow_maple_sapling","farmersdelight:cabbage_seeds","farmersdelight:onion","supplementaries:flax_seeds","create_stats:strawberry","garnished:bok_choy_seeds","garnished:nut_sapling","exile_wilderness:redwood_sapling"],
 "summer":["#culturaldelights:seasons/summer_crops","autumnity:foul_berries","farmersdelight:tomato_seeds","farmersdelight:onion","farmersdelight:rice","supplementaries:flax_seeds","createcafe:cassava_seeds","createcafe:coffee_seeds","create_stats:strawberry","create_stats:blueberry","createbb:ephedra_seeds"],
 "autumn":["#culturaldelights:seasons/autumn_crops","autumnity:maple_sapling","autumnity:red_maple_sapling","autumnity:orange_maple_sapling","autumnity:yellow_maple_sapling","autumnity:foul_berries","farmersdelight:cabbage_seeds","farmersdelight:onion","createcafe:coffee_seeds","create_stats:blueberry","garnished:bok_choy_seeds","garnished:nut_sapling","exile_wilderness:redwood_sapling"],
 "winter":["exile_wilderness:redwood_sapling"],
 "year_round":["farmersdelight:brown_mushroom_colony","farmersdelight:red_mushroom_colony"],
}
for s,ids in blocks.items(): w(f"{SS}/tags/block/{s}_crops.json",{"replace":False,"values":opt(ids)})
for s,ids in items.items(): w(f"{SS}/tags/item/{s}_crops.json",{"replace":False,"values":opt(ids)})
w(f"{SS}/tags/worldgen/biome/tropical_biomes.json",{"replace":False,"values":opt(["#c:is_hot/overworld","#c:is_jungle","#c:is_savanna","#c:is_desert","#c:is_badlands"])})
# calendar and sensor
w(f"{SS}/recipe/calendar.json",{"type":"minecraft:crafting_shaped","category":"equipment","pattern":["PPP","PIP","PPP"],"key":{"P":I("minecraft:paper"),"I":T("c:dyes/black")},"result":{"id":"sereneseasons:calendar","count":1}})
w(f"{SS}/recipe/season_sensor.json",{"type":"minecraft:crafting_shaped","category":"redstone","pattern":["GGG","BCB","###"],"key":{"G":T("c:glass_blocks"),"B":T("c:ingots/brass"),"C":I("sereneseasons:calendar"),"#":I("minecraft:cobblestone_slab")},"result":{"id":"sereneseasons:season_sensor","count":1}})
# ---- Dynamic Trees: guide book
w("dynamictrees/recipe/manual.json",OFF) if False else None
# ---- wave 2 (food request): c:foods/<fruit> tags so Create Cafe's fruit teas turn on for the fruits the pack has.
# Singular names only: Cafe's plural-tag recipes duplicate the singular ones (one way per tea).
C="c"
for t,ids in {"banana":["oritech:banana"],"blackberry":["twilightforest:blackberry"],"raspberry":["twilightforest:raspberry"],
              "blueberry":["create_stats:blueberry","twilightforest:blueberry"],"strawberry":["create_stats:strawberry"]}.items():
    w(f"{C}/tags/item/foods/{t}.json",{"replace":False,"values":opt(ids)})
print(n)
