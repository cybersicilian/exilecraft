# Food rows: id -> (calories, carbs, protein, fat, vitamins, tier, group, extras)
# extras: dict with table_effect, variety, poison, minutes
R,CF,CK,CX = "raw","campfire","cooked","complex"
def row(c,cb,p,f,v,t,g,**x): return dict(calories=c,carbs=cb,protein=p,fat=f,vitamins=v,tier=t,group=g,**x)

FD = {
 # produce and raw cuts
 "farmersdelight:cabbage_leaf": row(30,1,0,0,5,R,"fruit"),
 "farmersdelight:pumpkin_slice": row(50,3,0,0,5,R,"root"),
 "farmersdelight:bacon": row(200,0,5,8,0,R,"raw_meat",poison=0.2),
 "farmersdelight:chicken_cuts": row(110,0,5,1,0,R,"raw_meat",poison=0.3),
 "farmersdelight:cod_slice": row(100,0,4,1,1,R,"raw_fish",poison=0.1),
 "farmersdelight:salmon_slice": row(110,0,4,2,1,R,"raw_fish",poison=0.1),
 "farmersdelight:mutton_chops": row(140,0,4,3,0,R,"raw_meat",poison=0.1),
 "farmersdelight:minced_beef": row(150,0,5,3,0,R,"raw_meat",poison=0.15),
 "farmersdelight:ham": row(600,0,18,12,0,R,"raw_meat",poison=0.1),
 "farmersdelight:raw_pasta": row(150,6,1,0,0,R,"bread",poison=0.2),
 "farmersdelight:wheat_dough": row(150,6,1,0,0,R,"bread",poison=0.2),
 "farmersdelight:milk_bottle": row(120,3,3,3,2,R,"raw_meat"),
 # campfire: one raw ingredient over fire or smoke
 "farmersdelight:cooked_bacon": row(260,0,7,9,0,CF,"cooked"),
 "farmersdelight:cooked_chicken_cuts": row(160,0,6,2,0,CF,"cooked"),
 "farmersdelight:cooked_cod_slice": row(150,0,6,2,1,CF,"cooked"),
 "farmersdelight:cooked_salmon_slice": row(160,0,6,3,1,CF,"cooked"),
 "farmersdelight:cooked_mutton_chops": row(190,0,6,4,0,CF,"cooked"),
 "farmersdelight:beef_patty": row(200,0,6,4,0,CF,"cooked"),
 "farmersdelight:smoked_ham": row(800,0,24,14,0,CF,"preserved"),
 "farmersdelight:melon_popsicle": row(80,5,0,0,5,CF,"fruit"),
 # cooked: one technique at a kitchen station
 "farmersdelight:tomato_sauce": row(150,4,1,1,8,CK,"cooked"),
 "farmersdelight:bone_broth": row(200,1,6,2,4,CK,"cooked"),
 "farmersdelight:cooked_rice": row(300,12,2,0,1,CK,"cooked",variety="plain_rice"),
 "farmersdelight:apple_cider": row(200,9,0,0,6,CK,"preserved"),
 "farmersdelight:melon_juice": row(150,8,0,0,7,CK,"fruit"),
 "farmersdelight:hot_cocoa": row(250,9,3,4,1,CK,"cooked"),
 "farmersdelight:glow_berry_custard": row(350,9,4,5,6,CK,"cooked"),
 "farmersdelight:fruit_salad": row(300,10,1,0,14,CK,"fruit"),
 "farmersdelight:mixed_salad": row(250,6,1,0,14,CK,"fruit"),
 "farmersdelight:nether_salad": row(200,4,3,0,8,CK,"cooked",poison=0.3),
 "farmersdelight:onion_soup": row(500,10,4,4,8,CK,"cooked"),
 "farmersdelight:pumpkin_soup": row(550,10,6,5,10,CK,"cooked"),
 "farmersdelight:baked_cod_stew": row(650,8,12,6,8,CK,"cooked"),
 "farmersdelight:cabbage_rolls": row(450,6,8,4,8,CK,"cooked"),
 "farmersdelight:ratatouille": row(500,8,2,2,16,CK,"cooked"),
 "farmersdelight:barbecue_stick": row(450,3,10,6,6,CK,"cooked"),
 "farmersdelight:egg_sandwich": row(600,14,9,7,1,CK,"cooked"),
 "farmersdelight:chicken_sandwich": row(650,14,12,4,5,CK,"cooked"),
 "farmersdelight:hamburger": row(800,15,12,9,6,CK,"cooked"),
 "farmersdelight:bacon_sandwich": row(700,14,9,10,5,CK,"cooked"),
 "farmersdelight:mutton_wrap": row(700,14,11,7,5,CK,"cooked"),
 "farmersdelight:stuffed_potato": row(600,10,9,6,4,CK,"cooked"),
 "farmersdelight:bacon_and_eggs": row(750,0,14,14,1,CK,"cooked"),
 "farmersdelight:steak_and_potatoes": row(900,12,14,8,4,CK,"cooked"),
 "farmersdelight:roasted_mutton_chops": row(850,12,13,8,6,CK,"cooked"),
 "farmersdelight:grilled_salmon": row(700,4,13,8,6,CK,"cooked"),
 "farmersdelight:kelp_roll": row(600,12,4,1,10,CK,"cooked"),
 "farmersdelight:kelp_roll_slice": row(200,4,1,0,3,CK,"cooked"),
 "farmersdelight:salmon_roll": row(300,6,5,2,2,CK,"raw_fish"),
 "farmersdelight:cod_roll": row(300,6,5,1,2,CK,"raw_fish"),
 "farmersdelight:honey_cookie": row(150,8,1,2,0,CK,"bread",variety="cookie"),
 "farmersdelight:sweet_berry_cookie": row(150,8,1,2,1,CK,"bread",variety="cookie"),
 # complex: assembled from an intermediate (pie crust, pasta, dough, stock) or a feast
 "farmersdelight:dumplings": row(700,12,10,6,6,CX,"cooked",table_effect="steady_hands"),
 "farmersdelight:noodle_soup": row(800,12,12,6,8,CX,"cooked",table_effect="warm_belly"),
 "farmersdelight:pasta_with_mutton_chop": row(1000,18,10,8,10,CX,"cooked",table_effect="steady_hands"),
 "farmersdelight:squid_ink_pasta": row(950,18,10,6,10,CX,"cooked",table_effect="taut_line"),
 "farmersdelight:vegetable_noodles": row(850,16,5,3,16,CX,"cooked",table_effect="green_thumb"),
 "farmersdelight:apple_pie": row(3200,56,8,28,24,CX,"bread",table_effect="green_thumb"),
 "farmersdelight:apple_pie_slice": row(800,14,2,7,6,CX,"bread",table_effect="green_thumb",variety="pie_slice"),
 "farmersdelight:chocolate_pie": row(3600,56,12,36,4,CX,"bread",table_effect="sure_foot"),
 "farmersdelight:chocolate_pie_slice": row(900,14,3,9,1,CX,"bread",table_effect="sure_foot",variety="pie_slice"),
 "farmersdelight:sweet_berry_cheesecake": row(3600,48,16,36,16,CX,"cooked",table_effect="keen_nose"),
 "farmersdelight:sweet_berry_cheesecake_slice": row(900,12,4,9,4,CX,"cooked",table_effect="keen_nose",variety="pie_slice"),
 "farmersdelight:pumpkin_pie_slice": row(450,7,2,4,3,CX,"bread",table_effect="green_thumb",variety="pie_slice"),
 "farmersdelight:cake_slice": row(200,4,1,2,0,CX,"bread",table_effect="sure_foot",variety="cake_slice"),
 "farmersdelight:roast_chicken": row(1200,12,20,12,8,CX,"cooked",table_effect="sure_foot"),
 "farmersdelight:stuffed_pumpkin": row(1100,18,8,6,18,CX,"cooked",table_effect="keen_nose"),
 "farmersdelight:honey_glazed_ham": row(1300,16,20,14,6,CX,"cooked",table_effect="warm_belly"),
 "farmersdelight:shepherds_pie": row(1300,14,18,14,8,CX,"cooked",table_effect="sure_foot"),
 "farmersdelight:gleaming_salad": row(700,12,2,1,24,CX,"fruit",table_effect="green_thumb"),
 "farmersdelight:rice_roll_medley_block": row(2400,48,30,8,24,CX,"raw_fish",table_effect="taut_line"),
 "farmersdelight:roast_chicken_block": row(4800,48,80,48,32,CX,"cooked",table_effect="sure_foot"),
 "farmersdelight:stuffed_pumpkin_block": row(4400,72,32,24,72,CX,"cooked",table_effect="keen_nose"),
 "farmersdelight:honey_glazed_ham_block": row(5200,64,80,56,24,CX,"cooked",table_effect="warm_belly"),
 "farmersdelight:shepherds_pie_block": row(5200,56,72,56,32,CX,"cooked",table_effect="sure_foot"),
 "farmersdelight:gleaming_salad_block": row(2800,48,8,4,96,CX,"fruit",table_effect="green_thumb"),
 # never for people
 "farmersdelight:dog_food": row(300,2,8,4,0,R,"never",poison=0.6),
}

NUTS = ["almond","cashew","chestnut","hazelnut","macadamia","peanut","pecan","pistachio","walnut"]
CINDER_FX = {"almond":"haste","cashew":"speed","chestnut":"slow_falling","hazelnut":"speed_potent","macadamia":"fire_resistance","peanut":"effect","pecan":"resistance","pistachio":"night_vision","walnut":"strength"}
G = {}
for n in NUTS:
    G[f"garnished:ungarnished_{n}"] = row(90,2,2,4,1,R,"preserved",variety="raw_nuts")
    G[f"garnished:cracked_{n}"] = row(90,2,2,4,1,R,"preserved",variety="raw_nuts")
    G[f"garnished:{n}"] = row(130,2,3,5,2,CK,"preserved",variety="garnished_nuts")
    G[f"garnished:sweetened_{n}"] = row(170,6,3,5,1,CK,"preserved",variety="sweetened_nuts")
    G[f"garnished:honeyed_{n}"] = row(180,7,3,5,1,CK,"preserved",variety="honeyed_nuts")
    G[f"garnished:chocolate_glazed_{n}"] = row(200,6,3,8,1,CK,"preserved",variety="chocolate_nuts")
    G[f"garnished:cinder_{n}"] = row(140,3,3,5,1,CK,"preserved",variety="cinder_nuts")
    G[f"garnished:melted_cinder_{n}"] = row(150,3,3,6,1,CK,"preserved",variety="cinder_nuts")
    G[f"garnished:cinder_{n}_{CINDER_FX[n]}"] = row(150,3,3,6,1,CK,"preserved",variety="cinder_nuts")
G.update({
 "garnished:nut_mix": row(400,8,8,12,4,CK,"preserved",variety="nut_mix"),
 "garnished:sweetened_nut_mix": row(450,14,8,12,3,CK,"preserved",variety="nut_mix"),
 "garnished:honeyed_nut_mix": row(460,15,8,12,3,CK,"preserved",variety="nut_mix"),
 "garnished:chocolate_glazed_nut_mix": row(500,14,8,16,3,CK,"preserved",variety="nut_mix"),
 "garnished:garnished_sweet_berries": row(100,5,0,0,7,CK,"fruit",variety="glazed_berries"),
 "garnished:honeyed_sweet_berries": row(140,8,0,0,6,CK,"fruit",variety="glazed_berries"),
 "garnished:bitter_almond": row(80,2,2,4,1,R,"preserved",poison=0.3),
 "garnished:cashew_fruit": row(80,4,0,0,8,R,"fruit"),
 "garnished:chilled_apple": row(90,4,0,0,6,CF,"fruit"),
 "garnished:prickly_pear": row(80,4,0,0,7,R,"fruit"),
 "garnished:bok_choy": row(40,1,1,0,8,R,"fruit"),
 "garnished:bok_choy_leaf": row(20,0,0,0,4,R,"fruit"),
 "garnished:dulse_kelp": row(30,1,1,0,6,R,"fruit"),
 "garnished:vermilion_kelp": row(30,1,1,0,6,R,"fruit"),
 "garnished:dried_dulse_kelp": row(40,1,1,0,7,CF,"preserved"),
 "garnished:dried_vermilion_kelp": row(40,1,1,0,7,CF,"preserved"),
 "garnished:raw_polar_bear_meat": row(320,0,9,9,0,R,"raw_meat",poison=0.2),
 "garnished:cooked_polar_bear_meat": row(420,0,12,11,0,CF,"cooked"),
 "garnished:raw_tenebrous_meat": row(300,0,10,6,0,R,"raw_meat",poison=0.4),
 "garnished:cooked_tenebrous_meat": row(420,0,14,6,2,CF,"cooked"),
 "garnished:meat_scraps": row(80,0,3,2,0,R,"raw_meat",poison=0.2),
 "garnished:almond_cheese": row(300,2,8,10,1,CK,"preserved"),
 "garnished:sugar_cube": row(60,4,0,0,0,R,"never"),
 "garnished:slime_drop": row(40,3,0,0,0,CK,"never",variety="slime_drop"),
 "garnished:frost": row(20,1,0,0,0,CF,"never"),
 # Create kitchen dishes, cooked
 "garnished:salad": row(350,6,3,3,16,CK,"fruit"),
 "garnished:fishy_surprise": row(700,0,18,8,3,CK,"cooked",poison=0.2),
 "garnished:muesli": row(500,14,6,6,4,CK,"preserved"),
 "garnished:nut_nacho": row(200,6,2,3,0,CK,"bread"),
 "garnished:cashew_cookie": row(220,9,2,4,0,CK,"bread",variety="cookie"),
 "garnished:peanut_cinder_sandwich": row(650,14,8,9,1,CK,"cooked"),
 "garnished:yam_o_glow_puffs": row(300,9,1,1,5,CK,"cooked"),
 "garnished:coal_truffle": row(150,5,0,4,0,CK,"never",poison=0.2),
 "garnished:sturdy_waffle": row(450,14,3,5,0,CK,"bread"),
 "garnished:wheat_graze": row(150,5,1,0,0,CK,"bread"),
 "garnished:cashew_sorbet_scoop": row(150,6,1,2,2,CK,"fruit"),
 "garnished:sweet_tea": row(150,8,0,0,4,CK,"cooked"),
 "garnished:apple_cider": row(200,9,0,0,6,CK,"preserved"),
 "garnished:bitter_apple_cider": row(200,8,0,0,7,CK,"preserved",variety="cider"),
 "garnished:cryptic_apple_cider": row(200,8,0,0,7,CK,"preserved",variety="cider"),
 "garnished:cashew_mixture": row(150,6,1,1,4,CK,"preserved"),
 "garnished:walnut_gorge_cream": row(600,10,6,10,8,CK,"cooked"),
 "garnished:prickly_pear_stew": row(450,8,2,1,14,CK,"cooked"),
 "garnished:thorn_on_a_stick": row(250,6,1,0,8,CK,"fruit"),
 "garnished:mud_pie": row(10,0,0,0,0,R,"never",poison=0.8),
 "garnished:putrid_stew": row(150,0,4,2,0,CK,"never",poison=0.8),
 "garnished:incendiary_stew": row(100,0,1,0,0,CK,"never",poison=1.0),
 "garnished:overgrown_brew": row(350,10,1,0,10,CK,"cooked"),
 "garnished:illuminating_cocktail": row(200,6,0,0,6,CK,"preserved"),
 "garnished:rosy_cocktail": row(250,10,0,0,3,CK,"preserved"),
 "garnished:sinopia_rock_sweet": row(200,10,0,0,1,CK,"never"),
 "garnished:merry_treat": row(250,10,1,2,0,CK,"bread"),
 "garnished:nutty_melody": row(500,10,8,12,3,CK,"preserved"),
 "garnished:dusty_regale": row(400,10,4,4,2,CK,"preserved"),
 "garnished:stew_of_the_damned": row(300,2,6,2,1,CK,"never",poison=0.6),
 # Ocean
 "garnished:vermilion_stew": row(450,6,4,2,14,CK,"cooked"),
 "garnished:vast_brew": row(500,6,6,3,14,CK,"cooked"),
 "garnished:coral_wrapping": row(30,1,0,0,3,R,"never"),
 "garnished:murky_jelly": row(150,5,1,1,2,CK,"preserved"),
 "garnished:glow_ink_roll": row(600,12,4,1,10,CK,"cooked"),
 "garnished:glow_ink_roll_slice": row(200,4,1,0,3,CK,"cooked"),
 # complex Act 3 pastries and dishes (intermediates: venerable dough, cheese, garnish compound, tortilla)
 "garnished:baklava": row(1000,20,8,16,3,CX,"bread",table_effect="steady_hands"),
 "garnished:pecan_pie": row(3600,60,12,40,6,CX,"bread",table_effect="keen_nose"),
 "garnished:pecan_pie_slice": row(900,15,3,10,2,CX,"bread",table_effect="keen_nose",variety="pie_slice"),
 "garnished:brownie_walnuts": row(3200,48,12,40,2,CX,"bread",table_effect="steady_hands"),
 "garnished:brownie_walnuts_piece": row(800,12,3,10,1,CX,"bread",table_effect="steady_hands",variety="brownie"),
 "garnished:anniversary_cake": row(4800,80,16,48,8,CX,"bread",table_effect="sure_foot"),
 "garnished:anniversary_cake_slice": row(600,10,2,6,1,CX,"bread",table_effect="sure_foot",variety="cake_slice"),
 "garnished:cackling_pie": row(1200,22,8,16,4,CX,"bread",table_effect="keen_nose"),
 "garnished:nut_nacho_bowl": row(1000,18,12,16,3,CX,"cooked",table_effect="keen_nose"),
 "garnished:garnished_meal": row(1000,16,14,16,10,CX,"cooked",table_effect="keen_nose"),
 "garnished:shining_dish": row(1100,24,6,6,16,CX,"cooked",table_effect="keen_nose"),
 "garnished:porkchop_and_graze": row(1100,12,16,14,3,CX,"cooked",table_effect="sure_foot"),
 "garnished:cashew_sorbet_delight": row(900,20,6,10,10,CX,"fruit",table_effect="warm_belly"),
 "garnished:frosted_dessert": row(800,18,4,8,8,CX,"fruit",table_effect="warm_belly"),
 "garnished:nopalito_wrap": row(1000,14,14,10,12,CX,"cooked",table_effect="sure_foot"),
 "garnished:bristled_tortilla": row(250,10,2,1,1,CK,"bread"),
 "garnished:bewildered_pastry": row(1000,14,10,8,16,CX,"cooked",table_effect="taut_line"),
 "garnished:galvanic_haunting": row(900,6,12,6,16,CX,"cooked",table_effect="taut_line"),
 "garnished:champion_omelette": row(1400,6,26,20,8,CX,"cooked",table_effect="steady_hands"),
})
# venerable delicacies: one dish in six colours
for c in ["", "_red","_orange","_yellow","_green","_blue","_purple"]:
    G[f"garnished:venerable_delicacy{c}"] = row(900,20,6,10,6,CX,"bread",table_effect="sure_foot",variety="venerable_delicacy")
for c in ["blue","green","orange","purple","red","yellow"]:
    G[f"garnished:slime_drop_{c}"] = row(40,3,0,0,0,CK,"never",variety="slime_drop")
# Nether (Act 4-5) and End (Act 8)
NETHER = {
 "garnished:crimson_tusk": row(450,4,10,8,4,CK,"cooked"),
 "garnished:soul_khana": row(600,8,6,3,14,CK,"cooked"),
 "garnished:spirited_concoction": row(500,8,6,2,14,CK,"cooked"),
 "garnished:iniquitous_brew": row(450,6,4,2,14,CK,"cooked"),
 "garnished:warped_brew": row(450,6,4,2,14,CK,"cooked"),
 "garnished:omniscient_stew": row(500,6,8,3,14,CK,"cooked"),
 "garnished:molten_stew": row(600,6,6,6,10,CK,"cooked",poison=0.2),
 "garnished:piquant_pretzel": row(400,14,3,4,4,CK,"bread"),
 "garnished:senile_spread": row(150,2,4,2,1,CK,"preserved"),
 "garnished:senile_sweet_basalt": row(150,9,0,0,0,CK,"never",variety="senile_sweet"),
 "garnished:senile_sweet_blackstone": row(150,9,0,0,0,CK,"never",variety="senile_sweet"),
 "garnished:senile_sweet_scorchia": row(150,9,0,0,0,CK,"never",variety="senile_sweet"),
 "garnished:senile_sweet_scoria": row(150,9,0,0,0,CK,"never",variety="senile_sweet"),
 "garnished:bottled_malodorous_mixture": row(100,2,2,1,4,CK,"preserved",poison=0.3),
 "garnished:crestfallen_flora": row(100,2,0,0,8,CK,"preserved"),
 "garnished:phantom_steak": row(500,0,14,10,2,CK,"cooked"),
 "garnished:phantom_beef_patty": row(250,0,7,5,1,CK,"cooked"),
 "garnished:sepia_fungus": row(60,2,2,0,4,R,"fruit",poison=0.2),
 "garnished:soul_roots": row(30,1,0,0,3,R,"root",poison=0.2),
 "garnished:incandescent_petal": row(10,0,0,0,2,R,"fruit"),
 "garnished:phantom_burger": row(1100,16,16,12,6,CX,"cooked",table_effect="sure_foot"),
 "garnished:blazing_delight": row(1300,10,18,16,14,CX,"cooked",table_effect="warm_belly"),
 "garnished:grim_stew": row(1100,8,14,8,18,CX,"cooked",table_effect="warm_belly"),
 "garnished:ghandercken": row(1300,8,22,12,10,CX,"cooked",table_effect="warm_belly"),
 "garnished:cinder_roll": row(900,16,8,8,10,CX,"cooked",table_effect="warm_belly"),
 "garnished:tophet_brew": row(1000,8,10,8,18,CX,"cooked",table_effect="warm_belly"),
 "garnished:weeping_tangle": row(1000,10,10,12,12,CX,"cooked",table_effect="keen_nose",variety="tangle"),
 "garnished:wrapped_crimson_tangle": row(1000,10,10,10,14,CX,"cooked",table_effect="keen_nose",variety="tangle"),
 "garnished:wrapped_sepia_tangle": row(1000,10,10,10,14,CX,"cooked",table_effect="keen_nose",variety="tangle"),
 "garnished:wrapped_warped_tangle": row(1000,10,10,10,14,CX,"cooked",table_effect="keen_nose",variety="tangle"),
 "garnished:void_stroganoff": row(1300,12,18,14,10,CX,"cooked",table_effect="warm_belly"),
}
DEEP = {  # Act 6 (tenebrous meat from the deep dark)
 "garnished:gloomy_gathering": row(1200,4,24,10,10,CX,"cooked",table_effect="keen_nose"),
 "garnished:aching_tenebrous_clump": row(1300,14,16,18,4,CX,"cooked",table_effect="keen_nose"),
 "garnished:nopalito_wrap_supreme": row(1400,16,20,12,14,CX,"cooked",table_effect="sure_foot"),
}
END = {
 "garnished:chorus_cookie": row(200,8,1,2,2,CK,"bread",variety="cookie"),
 "garnished:chorus_cocktail": row(250,8,0,0,8,CK,"preserved"),
 "garnished:ender_jelly": row(150,6,2,0,4,CK,"preserved"),
 "garnished:ender_jelly_bottle": row(300,12,4,0,8,CK,"preserved"),
 "garnished:desolate_stew": row(500,8,6,2,14,CK,"cooked"),
 "garnished:desolate_spread": row(150,2,4,2,2,CK,"preserved"),
 "garnished:void_mixture": row(500,10,4,4,12,CK,"cooked"),
 "garnished:cosmic_brew": row(500,8,4,2,16,CK,"cooked"),
 "garnished:galactic_cane": row(200,10,0,0,2,CK,"never"),
 "garnished:hollowed_chorus_fruit": row(80,4,0,0,4,R,"fruit"),
 "garnished:chorus_tuft": row(30,1,0,0,2,R,"fruit"),
 "garnished:chorus_bowl": row(1200,18,10,8,18,CX,"cooked",table_effect="sure_foot"),
 "garnished:ethereal_concoction": row(900,10,8,4,18,CX,"cooked",table_effect="keen_nose"),
 "garnished:explorers_concoction": row(900,10,8,4,18,CX,"cooked",table_effect="keen_nose"),
 "garnished:farseer_brew": row(900,8,8,4,20,CX,"cooked",table_effect="keen_nose"),
 "garnished:shelled_dumpling": row(1200,12,18,10,10,CX,"cooked",table_effect="steady_hands"),
 "garnished:murky_macadamia_malice": row(1000,10,10,14,8,CX,"cooked",table_effect="taut_line"),
}
G.update(NETHER); G.update(DEEP); G.update(END)

CC = {}
for col,nm in [("","chocolate"),("black_","dark"),("white_","white"),("ruby_","ruby")]:
    pass
CC.update({
 "create_confectionery:bar_of_black_chocolate": row(250,10,2,8,0,CK,"preserved",variety="chocolate_bar"),
 "create_confectionery:bar_of_white_chocolate": row(260,12,2,8,0,CK,"preserved",variety="chocolate_bar"),
 "create_confectionery:bar_of_ruby_chocolate": row(260,11,2,8,1,CK,"preserved",variety="chocolate_bar"),
 "create_confectionery:bar_of_caramel": row(220,14,0,4,0,CK,"preserved",variety="caramel"),
 "create_confectionery:full_chocolate_bar": row(1500,60,12,48,0,CK,"preserved",variety="chocolate_bar"),
 "create_confectionery:full_black_chocolate_bar": row(1500,60,12,48,0,CK,"preserved",variety="chocolate_bar"),
 "create_confectionery:full_white_chocolate_bar": row(1560,72,12,48,0,CK,"preserved",variety="chocolate_bar"),
 "create_confectionery:full_ruby_chocolate_bar": row(1560,66,12,48,4,CK,"preserved",variety="chocolate_bar"),
 "create_confectionery:caramel_glazed_berries": row(150,8,0,1,5,CK,"fruit",variety="glazed_berries"),
 "create_confectionery:black_chocolate_glazed_berries": row(160,6,1,3,5,CK,"fruit",variety="glazed_berries"),
 "create_confectionery:white_chocolate_glazed_berries": row(160,7,1,3,5,CK,"fruit",variety="glazed_berries"),
 "create_confectionery:ruby_chocolate_glazed_berries": row(160,7,1,3,5,CK,"fruit",variety="glazed_berries"),
 "create_confectionery:dark_chocolate_glazed_berries": row(160,6,1,3,5,CK,"fruit",variety="glazed_berries"),
 "create_confectionery:marshmallow": row(100,6,1,0,0,CK,"preserved"),
 "create_confectionery:marshmallow_on_a_stick": row(200,12,2,0,0,CK,"preserved"),
 "create_confectionery:caramelized_marshmellow_on_a_stick": row(240,13,2,1,0,CF,"preserved"),
 "create_confectionery:chocolate_glazed_marshmallow": row(180,8,1,3,0,CK,"preserved",variety="glazed_marshmallow"),
 "create_confectionery:black_chocolate_glazed_marshmallow": row(180,8,1,3,0,CK,"preserved",variety="glazed_marshmallow"),
 "create_confectionery:white_chocolate_glazed_marshmallow": row(180,9,1,3,0,CK,"preserved",variety="glazed_marshmallow"),
 "create_confectionery:ruby_chocolate_glazed_marshmallow": row(180,9,1,3,0,CK,"preserved",variety="glazed_marshmallow"),
 "create_confectionery:candy_cane": row(120,8,0,0,0,CK,"never"),
 "create_confectionery:honey_candy": row(120,8,0,0,1,CK,"never",variety="candy"),
 "create_confectionery:gingerbread": row(250,10,2,3,0,CK,"bread"),
 "create_confectionery:gingerbread_man": row(250,10,2,3,0,CK,"bread"),
 "create_confectionery:gingerdough": row(150,6,1,0,0,R,"bread",poison=0.2),
 "create_confectionery:hot_chocolate_bottle": row(250,9,3,4,1,CK,"cooked"),
 "create_confectionery:soothing_hot_chocolate": row(350,15,4,4,1,CK,"cooked"),
})
for base in ["chocolate","black_chocolate","white_chocolate","ruby_chocolate","dark_chocolate"]:
    for s in ["","_1","_2","_3"]:
        if base=="dark_chocolate" and s: continue
        CC[f"create_confectionery:{base}_candy{s}"] = row(200,9,1,6,0,CX if base!="dark_chocolate" else CK,"preserved",variety="chocolate_candy",**({"table_effect":"steady_hands"} if base!="dark_chocolate" else {}))

CAFE = {
 "createcafe:blood_orange": row(80,4,0,0,8,R,"fruit"),
 "createcafe:mana_berries": row(80,4,0,0,6,R,"fruit"),
 "createcafe:cassava_root": row(160,9,1,0,2,R,"root",poison=0.5),
 "createcafe:coffee_fruit": row(20,1,0,0,2,R,"fruit"),
 "createcafe:oreo": row(200,8,1,4,0,CX,"bread",table_effect="steady_hands"),
 "createcafe:oreo_half": row(80,4,0,2,0,CK,"bread"),
 "createcafe:boba": row(100,6,0,0,0,CK,"cooked"),
 "createcafe:iced_coffee": row(20,0,0,0,1,CK,"cooked",variety="iced_coffee"),
 "createcafe:iced_coffee_milk": row(120,3,2,2,1,CK,"cooked",variety="iced_coffee"),
}
for f in ["banana","caramel","coconut","mint","raspberry","strawberry","vanilla"]:
    CAFE[f"createcafe:{f}_iced_coffee"] = row(150,7,1,1,1,CK,"cooked",variety="iced_coffee")
TEAS = ["aloe","apple","apricot","avocado","banana","barberry","blackberry","blood_orange","blueberry","cherry","citron","coconut","dragonfruit","durian","fig","gooseberry","grape","grapefruit","guava","jackfruit","kiwi","lavender","lemon","lime","lychee","mana_berry","mandarin","mango","orange","oreo","papaya","passionfruit","peach","persimmon","pineapple","plum","pomegranate","pomelo","pumpkin","raspberry","redlove","starfruit","strawberry","sweetberry","tamarind","vanilla","watermelon","yucca"]
for t in TEAS:
    CAFE[f"createcafe:{t}_milk_tea"] = row(350,12,3,3,5,CX,"cooked",variety="milk_tea",table_effect="warm_belly")
