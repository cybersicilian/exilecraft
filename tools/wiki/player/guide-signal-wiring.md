A lever clicks and the door stays shut. Check the block **under the lever** first. The switch needs a charged cell or a block storing energy against one of its six faces. A wire carries the command from there.

## Open an Iron Door

Bring a lever, an iron door, a [[minecraft:redstone_block|Cinnabar Block]] and a short run of [[exile_core:red_signal_wire|Red Signal Wire]].

1. Set the charged block into the floor. Mount the lever **on top**.
2. Stand the door a few blocks away. Start the wire **beside the lever**, level with it. Run the wire to the bottom half of the door.
3. Flip the lever. The door should open. Switch it off to close the door.

If the door stays open, check the first strand. Touching the charged block directly can keep the wire on even with the lever off.

At **Act 1**, combine a copper wire, two [[minecraft:redstone|Cinnabar Dust]] and red dye at a Workbench for eight strands. Loose dust is a crafting ingredient. Lay the strands to make a circuit. To make a cell, press nine dust with 100 mB of water in a basin. A cell loses charge over time and keeps its remaining charge when mined. Keep a charged cell at least three blocks from a spot where you work or sleep to avoid Hunger and Weakness.

**Spent cell?** Use the side of a Mason Table to cut it into decorative bricks. Change their finish at the Tinkering Table. Cutting a cell spends any charge it has left. At the same Tinkering Table, put in Glowstone to make a Signal Lamp.

A Framed Signal Source, a framed lever and a decorated Signal Torch all need a charged cell or an energy store beside them.

## Choose the Connection

| Job | Connection | Check |
| --- | --- | --- |
| Start or stop a device | Signal Wire | A door or switch turns on at any level above zero. |
| Run an electric motor | [[exile_core:red_wire|Energy Wire]] | Set the supply end to **Extract** and the motor end to **Insert** with a wrench. Check the power supply. |
| Set a belt’s speed | [[create:analog_lever|Analog Lever]] | Put a charged cell or an energy store beside the lever. Run Signal Wire from the lever to the drive. Each setting reaches the far end at the same strength. |
| Stop a shaft | [[create:clutch|Clutch]] | A signal disconnects the shaft. When the signal stops, the drive engages again. |

At **Act 3**, you can run all four colours. Different colours in one bundle stay separate. A switch touching that bundle can still trigger several colours at once. Give each input its own approach or close an unwanted connection with a wrench. Keep Energy Wire and Signal Wire in separate spaces.

## Send a Signal Level

Each colour carries a level from **0 to 15** over the whole run. If two levers on red supply 4 and 11, the far end reads 11. Lower the second lever to 2 and it reads 4. A receiver touching several colours gets the strongest one allowed out of that face.

Use a wrench on the strand facing a device. Each click advances one setting.

| Setting | What the Socket Does |
| --- | --- |
| Both | Reads ordinary signals and sends the line’s level to the device. This is the starting setting. |
| Insert | Sends the level to the device. |
| Extract | Reads the device without sending a level back. On a supported gauge it reads the dial. |
| Off | Closes that connection for this colour. |

Keep a charged cell or an energy store against a **Stepped Lever**, **Smoke Detector** or **Tornado Sensor**. If the supply runs flat, the control stops sending a signal. A cell touching the wire itself can still set the level.

## Read the Gauges

| Quantity | Unit | What to Look For |
| --- | --- | --- |
| Energy | J, kJ, MJ | A 1 MJ cell holds 1,000 kJ. A load of 2 kW drains it in 500 s. |
| Power | W, kW, MW | 1 W delivers 1 J each second. Compare the combined demand of your machines with the supply. |
| Shaft speed | RPM | Multiply W/RPM by the speed to find the power a machine needs. |
| Fluid | B, mB | One bucket holds 1,000 mB. At 250 mB/s it fills in 4 s. |
| Distance and speed | m, km, m/s | Each block is 1 m across. A vehicle at 10 m/s covers 1 km in 100 s. |
| Mass | kg | One ordinary stone block weighs 1 kg. Check the load before adding cargo. |
| Temperature | °C | Compare the temperature on the gauge with the recipe threshold. |

## Hold a Signal or Repeat a Pulse

- **Two buttons, one door.** Mount two stone buttons on separate charged cells. Wire one to the back of a [[create:powered_latch|Powered Latch]] and one to its side. The back turns it on. The side turns it off. Lead the front to the door.
- **Regular pulses.** Choose a [[exile_core:timer_1s|1 Second Timer]], [[exile_core:timer_3s|3 Second Timer]] or [[exile_core:timer_5s|5 Second Timer]]. Use it empty-handed to start or stop it. Each pulse lasts half a second. Run the wire from the timer to the device.
- **A hidden passage.** Fit an [[exile_core:actuator|Actuator]] to an ordinary solid block beside Signal Wire. The block becomes passable while the wire is on. Use wire cutters to recover the actuator.
- **A spell.** Run the wire to a [[guide-spellbuilding|Rune]]. Each change from off to on starts one scan.

## Combine Inputs

In **Act 4**, stack two [[exile_core:logic_gate_lamp|Logic Gate Lamps]] directly on a gate. Feed each lamp with its own Signal Wire. Take the output from the gate below the lamps, using a separate line. Test the two inputs one at a time and then together.

| Gate | When the Output Is On |
| --- | --- |
| [[exile_core:and_gate|AND]] | Both lamps are lit. |
| [[exile_core:or_gate|OR]] | At least one lamp is lit. |
| [[exile_core:xor_gate|XOR]] | Exactly one lamp is lit. |
| [[exile_core:nand_gate|NAND]] | At least one lamp is dark. |
| [[exile_core:nor_gate|NOR]] | Both lamps are dark. |
| [[exile_core:xnor_gate|XNOR]] | Both lamps match. |

The small ring at a gate’s output marks an inverted result. A [[exile_core:faulty_logic_gate_lamp|Faulty Logic Gate Lamp]] makes the output a matter of chance each time an input changes. Keep it out of a safety shutoff.

## Read a Level

**For a local reading**, take Wet Finger at Grounding 5. Stand by water or in the rain. With an empty hand, hold **Alt** and use the block. A signal or dial reads from 0 to 15. An energy store shows its charge and capacity in joules. Reading a dial leaves the line alone.

**To carry a machine reading**, select a measurement on the Control Unit Addon or Reactor Signal Port. Connect Signal Wire and click its socket twice with a wrench to reach **Extract** from **Both**. Run the wire to the receiver. Give a reactor shutoff command its own connection. You can also read the side or back of an Info Panel, a Particle Accelerator Sensor, a Speedometer, a Stressometer or a Composter this way.

**For automatic control**, place a [[create:stockpile_switch|Threshold Switch]] against a supported tank or inventory. Put a charged cell or an energy store beside the switch. Set the high and low marks. Run Signal Wire to a Clutch on the feed shaft. The switch changes state at the high mark and holds it until the level falls to the low mark.

**For a wireless run**, craft a pair of [[create:redstone_link|Signal Links]] with two Signal Wires of any colour. For a handheld remote, use one link and two more wires to make a [[create:linked_controller|Linked Controller]].

To connect two placed links, put the same two items in the same order on both. Sneak and use one link to make it the receiver. Feed the other from your circuit.

**For a relay**, fit four Signal Wires around a Wired Modem with an iron plate in each corner for a Computer Signal Relay. For the magical Signal Relay, put a Signal Wire above and below a Resonance Gem Block and fill the remaining slots with gold ingots. You can mix wire colours.

**For an energy supply**, sneak and touch a [[light_bulb_addon_create_crafts_and__addions:light_bulb|Light Bulb]] to the strand you want to test on an Energy Wire. **Test Lamp** gives you a little leeway on a near miss. Sparks and a chime mean the line is live. Smoke means the feed is cut or empty. The gauge shows the share of stored charge in the connected supplies.
