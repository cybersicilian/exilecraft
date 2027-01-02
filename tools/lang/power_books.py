"""Pack-specific manual instructions. Apply these before general terminology.

Keys are asset paths, so an unrelated translation, ingredient or device
with the same name is left alone. A missing phrase in a present page
is a prompt to review the new edition. Missing mods are allowed.
"""
import json
import re

IE = "assets/immersiveengineering/manual/"
AE = "assets/ae2/ae2guide/example-setups/"
ORI = "assets/oracle_index/books/oritech/"
TINKER = "assets/tconstruct/book/puny_smelting/en_us/"
BOTANIA = "assets/botania/patchouli_books/lexica_botania/en_us/entries/"
CELES = "assets/celestech/wiki/en_us/"

# English Lexicon addresses have incoming links. Keep the entry IDs, category
# and advancement unlocks. Use the workshop parts that perform those jobs.
LEXICON = {
    "ender/force_relay.json": ("create:mechanical_piston", "pistonRelay", (0, 1, 2)),
    "devices/open_crate.json": ("create:chute", "openCrate", (0, 1, 2)),
    "devices/craft_crate.json": ("create:mechanical_crafter", "craftCrate", (0, 1, 4, 7)),
    "ender/red_string.json": ("create:andesite_funnel", "redString", (0, 1, 5, 6, 9, 10)),
}

# Keep the layout's anchor names. Other locales and cross-references share
# these keys. Item displays show live components without old device recipes.
DIAGRAMS = {
    "redstone_wiring": {"coil": "exile_core:red_signal_wire", "connector": "minecraft:lever",
                         "bundled": "exile_core:blue_signal_wire"},
    "redstone_probe": {"start": "create:stockpile_switch"},
    "redstone_state_cells": {"start": "create:powered_latch"},
    "redstone_timer": {"start": "exile_core:timer_1s"},
    "redstone_switchboard": {"start": "exile_core:blue_signal_wire"},
    "logic_unit": {"unit": "exile_core:and_gate"},
    "machine_interface": {"recipe": "create:stockpile_switch"},
    "item_batcher": {"recipe": "create:clutch"},
    "charging_station": {"recipe": "light_bulb_addon_create_crafts_and__addions:light_bulb"},
    "silo": {"start": "create:item_vault"},
    "tank": {"start": "create:fluid_tank"},
    "storage_crates": {"crate": "exile_core:oak_chest", "reinforced_crate": "create:stockpile_switch"},
}

WORKSHOP = {
    "redstone_wiring": (
        "Signal Wire", "A Switched Door",
        "<&coil>Press nine Cinnabar Dust in a basin with 100 mB of water.<np>"
        "<&connector>Mount a lever on the charged Cinnabar Block.<br>"
        "Place Red Signal Wire beside the lever, level with it. Lead the wire to an iron door. Flip the lever to open it.<np>"
        "<&bundled>A wire touching the cell itself can stay on. Leave a gap between the line and the cell. "
        "Separate control lines by colour. Use Energy Wire to feed machines that need power."),
    "redstone_probe": (
        "Reading a Machine", "Local Dials and Automatic Control",
        "Look at the machine panel first. With the Wet Finger perk, hold Alt and use a wet, empty hand on a part "
        "with a dial. Readings run from 0 to 15. Measuring a part leaves its neighbours alone.<br>"
        "For a storage alarm, fit a Threshold Switch to a supported inventory or tank. Put a charged cell or a block "
        "storing energy beside the switch. Set its high and low marks, then carry its output to the alarm with Signal Wire."),
    "redstone_state_cells": (
        "Powered Latch", "Keep a Switch On",
        "Run Signal Wire to the back of a Powered Latch. A pulse there switches it on. A pulse from the side switches "
        "it off. Use a separate wire for each input.<br>Connect the front to a Clutch. One button can stop the shaft "
        "and the other can restart it. Mount each button on a charged cell."),
    "redstone_timer": (
        "Workshop Timers", "Regular Pulses",
        "Choose a 1 Second Timer, 3 Second Timer or 5 Second Timer. Use the timer empty-handed to start it. "
        "Each pulse lasts half a second. Run Signal Wire beside the timer to carry the pulses to a device. "
        "Use the timer again to stop it."),
    "redstone_switchboard": (
        "Signal Colours", "Crossing Two Circuits",
        "Run red and blue Signal Wire through the same space. The strands stay separate. "
        "Keep the outputs separate at the device too. A device touching both lines can receive either signal.<br>"
        "Use a wrench to turn off a connection on a side that should stay isolated."),
    "logic_unit": (
        "Logic Gates", "A Two-Input Switch",
        "<&unit>Stack two Logic Gate Lamps on an AND Gate. Run one Signal Wire to each lamp. Keep the two input lines "
        "separate. The gate sends a signal only while both lamps are lit.<br>"
        "Take the output from the gate itself. For a circuit that responds to either input, use an OR Gate."),
    "machine_interface": (
        "Threshold Switch", "Keep a Buffer Full",
        "<&recipe>Put a Threshold Switch against a supported tank or inventory. Supply the switch with a charged cell or "
        "adjacent energy store. Set a high mark and a low mark. The output changes at the high mark and stays there "
        "until the level drops to the low mark.<br>Run Signal Wire to the Clutch on the feed shaft. "
        "Test the cutoff with a small batch before leaving it running."),
    "item_batcher": (
        "Batch Control", "Count Stock in a Buffer",
        "<&recipe>Set a Threshold Switch against the buffer, then give it an adjacent charged cell or energy store. "
        "Filter it to count the item you want. Set the upper and lower marks. "
        "Run Signal Wire from the switch to a Clutch so the infeed pauses while you clear the batch."),
    "charging_station": (
        "Checking a Supply", "Test Lamp",
        "<&recipe>Sneak and touch a Light Bulb to one strand on an Energy Wire. Test Lamp steadies a near miss. "
        "A chime and sparks mean the line is live. Smoke means a cut or empty feed. "
        "The gauge reports the share of charge in the stores feeding the line. Check a tool’s own charge on the tool."),
    "silo": (
        "Bulk Item Storage", "Monitoring a Vault",
        "Lead items into an Item Vault with a funnel. Fit a Threshold Switch against the vault and supply the switch "
        "with a charged cell or energy store. Filter the switch to count one material. "
        "Use its upper and lower marks to control the feed through Signal Wire."),
    "tank": (
        "Fluid Storage", "Monitoring a Tank",
        "Connect a Fluid Tank with Fluid Pipes. Fit a Threshold Switch against the wall and place a charged cell "
        "or a block storing energy beside the switch. Lead the output to the Clutch on the pump. "
        "Check that the pump stops when the tank fills and restarts below the lower mark."),
    "storage_crates": (
        "Stored Items", "Checking a Chest",
        "<&crate>Open a chest to count its contents.<np><&reinforced_crate>To switch a feed automatically, place a Threshold Switch against the chest. "
        "Supply the switch with an adjacent charged cell or energy store. Set its two marks and connect Signal Wire to "
        "the machine that feeds the chest."),
}

BUCKETS = {
    "bucket-filler.md": """# Bucket Filler

Use a <ItemLink id="create:spout" /> to fill empty buckets. For the reverse route, see [Bucket Emptier](bucket-emptier.md).

1. Pipe the fluid into the Spout. Leave one open block between the Spout and the belt below it.
2. Send an empty bucket down the belt. Wait for the Spout to fill it, then collect the filled bucket at the far end.
3. For [autocrafting](../ae2-mechanics/autocrafting.md), encode a processing pattern for one bucket of the supplied fluid. Feed the empty bucket from the <ItemLink id="pattern_provider" /> into the line and return the filled bucket through an <ItemLink id="import_bus" />.

Use one fluid per line. Check that the first filled bucket returns before queuing a batch.""",
    "bucket-emptier.md": """# Bucket Emptier

Pass a filled bucket over a <ItemLink id="create:item_drain" />. For the reverse route, see [Bucket Filler](bucket-filler.md).

1. Feed one filled bucket onto the drain from a belt. Connect a pipe and pump to carry the fluid into a tank.
2. Collect the empty bucket on the far side. Leave room for the fluid in the tank before sending more buckets.
3. For [autocrafting](../ae2-mechanics/autocrafting.md), send the filled bucket from a <ItemLink id="pattern_provider" />. Bring the fluid back through an <ItemLink id="import_bus" /> on the tank and collect the empty bucket separately.

Test with one bucket. Check both the tank level and the empty bucket at the end of the line.""",
}

PORT = ("The port can also be used with a comparator to output data. It has 3 modes:",
        "Read the port with Wet Finger or set a Signal Wire socket to **Extract**. Use a separate connection for commands. Choose a reading.")
EDITS = {
    IE + "en_us/basic_tools.txt": [
        ("Multimeters can also be used to read redstone levels of blocks such as redstone connectors and redstone dust.",
         "For a local signal reading, take Wet Finger. Hold Alt and use a wet, empty hand on a signal source.")],
    IE + "en_us/current_transformer.txt": [
        ("If a comparator is attached to the base of the transformer, it will output a signal from 0-15 depending upon "
         "the fill ratio of the wire's maximum transfer rate.",
         "Read the base with Wet Finger. The dial shows the share of the wire’s maximum transfer rate in use, from 0 to 15.")],
    IE + "en_us/pipe_valve.txt": [("<link;redstone_wiring;connectors>", "<link;redstone_wiring;Signal Wire>")],
    IE + "en_us/radio_tower.txt": [("<link;redstone_wiring;redstone interface connector;bundled>", "<link;redstone_wiring;signal connection>")],
    CELES + "automatizacion.json": [
        ("Redstone and comparator", "Control and Progress"),
        ("A redstone pulse on the controller or any wall counts as pressing **FABRICATE** on the Fabricator or "
         "**Confirm** on the Foundry: one batch per pulse. A comparator against the controller or any wall outputs "
         "1 to 14 while it works, depending on how far along it is, and 15 when something is waiting in the output.",
         "Run Signal Wire to the controller or a wall. Each pulse starts one batch, just like **FABRICATE** on the "
         "Fabricator or **Confirm** on the Foundry. With Wet Finger, check the dial there. It rises from 1 to 14 "
         "as work advances and reads 15 when output is waiting.")],
    CELES + "tanques.json": [
        ("A comparator next to the tank reads how full it is, from 0 (empty) to 15 (full).",
         "Check the tank with Wet Finger. The dial runs from 0 for empty to 15 for full.")],
    ORI + "content/logistics/small_storage_block.mdx": [
        ("The fill level can be measured with a comparator.", "Read the charge with Wet Finger.")],
    ORI + "content/logistics/small_tank_block.mdx": [
        ("A comparator output reflects the tank's fill level.", "Read the fill level with Wet Finger.")],
    ORI + "content/machines/addons/machine_redstone_addon.mdx": [
        ("A comparator attached to the addon can output a\nsignal based on energy storage, inventory contents, or recipe progress.",
         "Select stored energy, slot fill, recipe progress or activity. Read the dial with Wet Finger or set the Signal Wire socket facing the addon to **Extract**.")],
    ORI + "content/machines/powergen/steam_engine_block.mdx": [
        ("With some tanks, comparators and redstone you can build a self-sustaining loop.",
         "Fit a powered Threshold Switch to a tank and run Signal Wire to the pump’s Clutch to regulate the supply.")],
    ORI + "content/arcane/spawner_controller_block.mdx": [
        ("- **Redstone Control**: Applying a redstone signal to the controller will disable \nit, stopping all spawning operations.",
         "- **Signal Control**: Send a signal to the controller to stop spawning.")],
    ORI + "content/machines/utility/drone_port_block.mdx": [
        ("- **Inventory Slot Measure**: Signal strength based on the largest \namount of material (item or fluid).",
         "- **Inventory Slot Measure**: Read the largest amount of any one item or fluid."),
        ("The redstone addon enables advanced comparator outputs:", "Fit a Signal Addon and select a dial reading:")],
    ORI + "content/nuclear/reactor_redstone_port.mdx": [PORT],
    ORI + "docs/reactor/components.mdx": [PORT],
    ORI + "content/particle/accelerator_sensor.mdx": [
        ("A comparator can then provide a redstone signal based on that speed.", "Read the sensor with Wet Finger or set its Signal Wire socket to **Extract**.")],
    ORI + "docs/particle_accelerator.mdx": [
        ("A comparator can then provide a redstone signal based on the particle's speed. The following table shows the required speed for each redstone level:",
         "Read the sensor with Wet Finger or set its Signal Wire socket to **Extract**. The table gives the speed for each level.")],
    TINKER + "casting/automation.json": [
        ("Comparators also make redstone turn funny colors when connected to a basin or table, and a redstone pulse can be used to swap the input and output.",
         "Check the dial on a basin or table with Wet Finger. Send a pulse along Signal Wire to swap the input and output.")],
    "assets/parcool/parcool_guide/en_us/zipline.md": [
        ("When you input redstone signal to your hook, the zipline will be *powered zipline*.  \n"
         "Powered zipline give acceleration bigger than gravity, so it enable you to go upward by zipline.",
         "Run Signal Wire from a powered switch to the hook. Switch it on to ride the zipline uphill.")],
    "assets/dynamictrees/patchouli_books/guide/en_us/entries/mechanics/rooty_soil.json": [
        ("]\n} ", "]\n}"),
        ("Comparators can be used to sense soil fertility level.", "Check the soil’s fertility with Wet Finger.")],
    TINKER + "movingfluids/faucet2.json": [
        ("Faucets respond to redstone signals, so simply placing an activated lever next to it will make it constantly pour out its contents.",
         "Mount a lever on a charged Cinnabar Block. Run Signal Wire from the lever to the faucet and switch it on for a continuous pour.")],
    TINKER + "movingfluids/channel2.json": [
        ("Channels respond to redstone as well. Powering it will enable and disable downwards flowing.",
         "Run Signal Wire to the channel to switch the downward flow on or off.")],
    TINKER + "worktable/toggle_interaction.json": [
        ("Levers don't just switch redstone, they also let you toggle", "Levers also let you toggle")],
    "assets/hexalia/patchouli_books/verdant_grimoire/en_us/entries/technical/automation.json": [
        ('"title": "Redstone"', '"title": "Signal Control"'),
        ("The Mortar and Pestle can be triggered using redstone, allowing its processing to be automated.",
         "Run Signal Wire from a timer to the Mortar and Pestle to start processing with a pulse.")],
    BOTANIA + "misc/dispenser_tweaks.json": [("minecraft:dispenser", "create:deployer")],
}


COMBS = "assets/complicated_bees/patchouli_books/field_guide/en_us/entries/started/combs.json"
PRESSING = (
    "In Act 2, run a $(item)Mechanical Press$() from a rotating shaft. Set a Depot under the press and put "
    "one comb on it. Collect the products after the press rises.",
    "A Cinnabar Comb can yield Beeswax and Honey Droplets. Mine Cinnabar Ore for the dust used in wiring. "
    "Press a Royal Comb for a chance at Royal Jelly.",
    "For a steady supply, run a belt under the press and collect the products at the far end. "
    "In Act 7 an Oritech Centrifuge can also process combs using electricity.",
)


def adapt(path, text):
    """Preserve original line endings, book navigation and unrelated pages."""
    nl = "\r\n" if "\r\n" in text else "\n"
    if path == COMBS:
        entry = json.loads(text)
        if entry.get("icon") != "complicated_bees:comb" or entry.get("category") != "complicated_bees:started":
            raise ValueError(f"Review changed guide entry {path}")
        entry["pages"] = [{"type": "patchouli:text", "text": page} for page in PRESSING]
        return (json.dumps(entry, ensure_ascii=False, indent=2) + "\n").replace("\n", nl)
    if path.startswith(IE):
        name = path.rsplit("/", 1)[-1].rsplit(".", 1)[0]
        if name in WORKSHOP:
            if path == IE + "en_us/" + name + ".txt":
                return nl.join(WORKSHOP[name]) + nl
            if path == IE + name + ".json":
                diagrams = DIAGRAMS[name]
                if set(json.loads(text)) != diagrams.keys():
                    raise ValueError(f"Review changed manual anchors in {path}")
                layout = {key: {"type": "item_display", "id": {"id": item}} for key, item in diagrams.items()}
                return (json.dumps(layout, indent=2) + "\n").replace("\n", nl)
    if path.startswith(AE) and path[len(AE):] in BUCKETS:
        header, sep, _body = text.partition(nl + "---" + nl)
        if not sep:
            raise ValueError(f"Guide metadata missing in {path}")
        return header + sep + nl + BUCKETS[path[len(AE):]].replace("\n", nl) + nl
    if re.fullmatch(r"assets/minetorio/guide/guide(?:_[a-z]{2}_[a-z]{2})?\.json", path):
        return re.sub(r'("icon"\s*:\s*")minecraft:comparator(")', r'\1minecraft:lever\2', text)
    if path.startswith(BOTANIA) and path[len(BOTANIA):] in LEXICON:
        icon, key, pages = LEXICON[path[len(BOTANIA):]]
        entry = json.loads(text)
        if entry["name"] != "botania.entry." + key:
            raise ValueError(f"Review changed Lexicon entry {path}")
        entry["icon"] = icon
        entry["pages"] = [{"type": "text", "text": f"botania.page.{key}{n}"} for n in pages]
        return (json.dumps(entry, ensure_ascii=False, indent=2) + "\n").replace("\n", nl)
    for old, new in EDITS.get(path, ()):
        old, new = old.replace("\n", nl), new.replace("\n", nl)
        if old not in text and new not in text:
            raise ValueError(f"Review changed manual {path} near {old[:45]}")
        text = text.replace(old, new)
    return text
