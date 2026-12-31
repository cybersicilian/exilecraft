"""Material schedules for structures which keep the world as their body.

The selected key is the actual structural member of the drawing. The complete
course is rebuilt in one frame grade or a suitable higher grade. Magazine,
door, drive, sampling, socket and native wall port cells are never eligible.
"""

# Grade, structural key, cargo contract. The class name refers to the original
# structural palette. No eligibility is inferred from the shape of a neighbouring block.
SITES = {
    "factory_hall": ("cobalt", "F", "room"),
    "storehouse": ("primitive", "F", "counter"),
    "anti_air_battery": ("cobalt", "F", "magazine"),
    "arcane_shield_generator": ("cobalt", "N", "magazine"),
    "archers_nest": ("primitive", "F", "magazine"),
    "artillery_battery": ("brass", "F", "magazine"),
    "ballista_tower": ("brass", "F", "magazine"),
    "frost_spire": ("steel", "Q", "magazine"),
    "gatehouse": ("primitive", "F", ""),
    "grave_bell": ("steel", "N", "magazine"),
    "musket_emplacement": ("brass", "F", "magazine"),
    "seismic_listening_station": ("brass", "F", ""),
    "storm_coil": ("cobalt", "N", "magazine"),
    "strategic_defense_array": ("duratium", "N", "magazine"),
    "watchtower": ("primitive", "F", ""),
}


def parts(name, data):
    grade, frame, store = SITES[name]
    props = data["properties"]
    fort = props.get("fortification")
    if fort:
        assert frame not in fort["upgrades"] and frame not in ("M", "!", "C", "G", "O")
        assert bool(store) == (fort["job"] not in {"gate", "watch", "seismic"})
    assert frame not in data.get("addon_slots", [])
    assert frame in data["keys"] and frame != data["controller"]
    assert any(frame in row for layer in data["layers"] for row in layer)
    if store=="room" or store=="counter":
        return grade, frame, {"input": store, "output": store}
    return grade, frame, {"input": store} if store else {}


def forbidden(name, data, frame, positions, directions):
    layers = data["layers"]
    width, depth = len(layers[0][0]), len(layers[0])
    for x,y,z in positions:
        for dx,dz in directions.values():
            if 0 <= x+dx < width and 0 <= z+dz < depth:
                continue
            # Keep both the corridor and the operator's approach clear.
            if name in ("factory_hall", "storehouse"):
                if any(layer[z][x] in "DC" for layer in layers):
                    yield [x,y,z,dx,dz]
            elif name == "gatehouse" and dz and abs(x-width//2)<=1:
                yield [x,y,z,dx,dz]
            elif name in {"artillery_battery","musket_emplacement","ballista_tower","archers_nest"} and dz<0:
                yield [x,y,z,dx,dz]
            elif y>2:
                yield [x,y,z,dx,dz]
