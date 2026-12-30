package com.cybersicilian.exile_core.ui.client.machine;

/** The moving cuts share one nearest-sampled sheet with the meter and switch housings. */
enum RackSprite {
    FASCIA(126,97), LABEL(83,15), NUMBER(99,15), HOT(15,15), COLD(15,15), CHECK(15,15), CROSS(15,15),
    RIM(62,62), SWEEP(88,48), IVORY(88,37), WATCH(64,61), PIN(33,6), FOIL(33,6), MARKER(9,8),
    THERMAL(32,60), BULB(13,13), CYLINDER(45,60), VITRINE(45,60), MENISCUS(37,6),
    TURBINE(100,53), IMPELLER(37,37), HOSE(100,22), SPRING(55,8), WEIGHT(17,15),
    AMBER_CELL(9,40), EMPTY_CELL(9,40), SOCKETS(91,46), GEM(6,46), GEM_OFF(6,46),
    COUNTER(96,49), REEL(14,27), BULKHEAD(45,48), BELT(92,27), STOPPER(21,46),
    RING(35,35), PIPE_TEE(84,14), RESERVOIR(97,39), TICKET(71,15), TAPE(98,54),
    SAW(59,59), GEAR(49,49), CROWN(8,8), SPRITE(5,5),
    SLIDE(33,55), LEVER(61,16), WHITE_BASE(86,55), CONTACT(47,28), BUS(49,40), EBONY(52,13),
    TRACK(83,24), BALL(22,22), PORCELAIN(36,33), THROW(9,31), MICA(82,50), ENAMEL(63,60),
    START(52,52), DANGER(73,50), STOP(48,42), COLLAR(46,28), RESET(33,31), GUARD(57,45),
    KEYBED(83,46), KEY(31,40), KEY_DOWN(31,40), KEYWAY(59,59), KEY_BIT(33,24), FOB(17,20),
    ROCKER(49,60), PADDLE(28,26), LINK(8,14), PULL(45,34), HOOK(31,16), KNOB(40,40), TRIM(47,47),
    FINE(31,31), WHEEL(59,59), DIGITS(78,56), BARREL(18,34), TOOTHED(90,46), ARM(10,44),
    HANDLE(44,15), RAIL(90,22), THUMB(23,22), LOW(22,18), HIGH(22,18),
    FADER(14,57), BLUE(25,13), IVORY_KNOB(25,13), BRONZE(25,13),
    FLYWHEEL(60,60), BRACE(35,14), CRANK(31,17), PUMP(52,45), PLUNGER(60,15),
    WIND(65,34), PAWL(27,18), HOPPER(68,56), GATE(67,15);

    static final int HEIGHT=1024;
    final int width,height;
    int u,v;
    RackSprite(int width,int height) { this.width=width;this.height=height; }
    static {
        InstrumentSprite.pack(values(),s->s.width,s->s.height,(s,x,y)->{
            if (y+s.height*InstrumentSprite.DETAIL+2>HEIGHT) throw new ExceptionInInitializerError("Fittings sheet overflow");
            s.u=x;
            s.v=y;
        });
    }
}
