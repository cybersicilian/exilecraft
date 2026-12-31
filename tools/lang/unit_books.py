"""Pack measurements on guide pages where a unit and its value are in separate fields."""
import re

import physical_units as units
from power_terms import readable

# The same Oritech header describes storage in one row and throughput in another.
_STAT = re.compile(r'^( +)((?:Basic |Exo )?RF Capacity|RF per [a-z]+|Max RF (?:input|output)|RF/t): "(\d[\d,]*)([^"]*)"', re.M)


def _stat(match):
    label = match[2]
    rate = label.startswith("Max") or label == "RF/t"
    value = units.display(match[3] + (" RF/t" if rate else " RF"))
    label = label.replace("RF/t", "Power").replace("Max RF", "Max").replace("RF", "Energy")
    return f'{match[1]}{label}: "{value}{match[4]}"'


def _reactor_power(text):
    # The seventh column is output per tick. Rod, pulse and vent counts are discrete.
    if "RF Generated" not in text:
        return text
    lines = text.splitlines(keepends=True)
    for i, line in enumerate(lines):
        cells = line.split("|")
        if len(cells) == 12 and cells[7].strip().isdigit():
            value = int(cells[7]) * units.JOULES_PER_FE * units.TICKS_PER_SECOND // 1000
            cells[7] = f" {value}".ljust(len(cells[7]))
            lines[i] = "|".join(cells)
    return "".join(lines).replace("RF Generated", "Power (kW)").replace("0 C |", "0 °C |")


def _oritech(path, text):
    if path.endswith("/reactor/designs.mdx"):
        text = _reactor_power(text)
    text = _STAT.sub(_stat, text)
    text = text.replace("`sqrt(distance) * 50 + 1024` RF", "`sqrt(distance) * 5 + 102.4` kJ")
    text = text.replace("> power = 5 * (speed+0.5)^2", "> energy (J) = 500 * (speed+0.5)^2")
    text = (text.replace("50 buckets per tick", "1,000 B/s")
            .replace("one full stack  every tick", "20 full stacks per second")
            .replace("100-tick recipe", "5 s recipe"))
    return readable(text, _machine_prose)


def _machine_prose(text):
    text = units.display(text)
    text = (text.replace("energy (RF)", "energy").replace("RF energy", "energy")
            .replace("RF power", "power").replace("RF Capacity", "Energy Capacity")
            .replace("Max RF transfer", "Max Transfer").replace("RF/t", "power")
            .replace("each RF", "each joule").replace("thousands of RF", "high power")
            .replace("RF source", "power source"))
    return re.sub(r"(?<![\w./:])RF(?![\w/:-]|\.\w)", "energy", text)


def _network(text):
    text = re.sub(r"AE2 does not use Forge Energy .*?its own unit, AE\. This conversion is one-way\. Energy can be converted by",
                  "Energy flows into the network through", text, flags=re.S)
    text = re.sub(r"The ratios for conversion of Forge Energy .*?2 AE \(Fabric\)",
                  "The network reports stored energy in joules and power in watts. A 1 kW supply delivers 1 kJ each second.",
                  text, flags=re.S)
    text = text.replace("[energy](../ae2-mechanics/energy.md) stored\nin your network.",
                        "[energy](../ae2-mechanics/energy.md) stored\nin your network. Set the threshold in kJ, in steps of 0.2 kJ.")
    text = text.replace("energy.md),\nAE.", "energy.md).")
    text = re.sub(r"AE2's power \(AE\) or (?:Fabric/)?Forge Energy \((?:E/)?FE\)",
                  "network power or an external energy supply", text)
    text = re.sub(r"^\* +.*?global setting to view energy in AE or E/FE\.?\r?\n", "", text, flags=re.M)
    return (text.replace("how much AE ", "how much energy ").replace("tax on FE ", "tax on energy ")
            .replace("amounts of AE.", "amounts of energy.").replace("*billions* of AE", "*hundreds of gigajoules*")
            .replace("small AE energy", "small energy")
            .replace('**Generation Rate:** <ae2:ConfigValue name="crystalResonanceGeneratorRate"/> AE/t',
                     'Use a <ItemLink id="network_tool" /> to check the power supplied to the network.'))


def _stellar(text):
    # A cable tier list and two stores imply the unit after the first number.
    text = (text.replace("FE, the five cables and how energy gets around", "The five cables and how energy moves")
            .replace("All the mod's energy is measured in **FE**, the same unit almost every tech mod uses, so cables and batteries from other mods work too.",
                     "Batteries store **joules**. Cable ratings and machine power are in **watts**. One watt delivers one joule per second.")
            .replace("Each cable lets a maximum per tick through", "Each cable limits the power sent")
            .replace("1,000,000 more per cell", "100 MJ more per cell")
            .replace("1 million FE for the blue star, 2 for the supergiant and 4 for the hypergiant",
                     "100 MJ for the blue star, 200 MJ for the supergiant and 400 MJ for the hypergiant")
            .replace("600, 1,440, 3,600 and 9,600** at tiers", "1.2, 2.88, 7.2 and 19.2 MW** at tiers")
            .replace("40 to 3,000 FE/t", "80 kW to 6 MW")
            .replace("within 8 blocks of its front", "within 8 m of its front"))
    return re.sub(r"(?<![\w.,])([0-9]+(?:,[0-9]{3})*) K\b", lambda m:
                  f"{int(m[1].replace(',', '')) - 273.15:,.2f} °C", text)


def adapt(path, text):
    if path.startswith("assets/celestech/wiki/en_us/"):
        return _stellar(text)
    if path.startswith("assets/oracle_index/books/oritech/") and "/translated/" not in path:
        return _oritech(path, text)
    if path.startswith("assets/ae2/ae2guide/") and not re.search(r"/_?[a-z]{2}_[a-z]{2}/", path):
        return _network(text)
    if path.startswith("assets/complicated_bees/patchouli_books/field_guide/en_us/"):
        return (text.replace("oomph (or RF)", "energy")
                .replace("oomph! (or as others like to call it, Redstone Flux a.k.a. RF)", "energy!")
                .replace("of RF,", "of energy,").replace("more RF!", "more energy!"))
    if path == "assets/minetorio/guide/guide.json":
        return (text.replace("Forge Energy (1 kW is 1 FE a tick by default)", "energy through standard cables")
                .replace("Forge Energy (FE)", "energy"))
    return text
