package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile.rules.sense.Legibility;
import com.cybersicilian.exile_core.reading.Reading;
import com.cybersicilian.exile_core.reading.ReadingPerks;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.tongue.Tongues;
import com.cybersicilian.exile_core.tongue.client.TongueScripts;
import com.cybersicilian.exile_core.tongue.client.TongueText;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** The tag's ink is in the Order's Cant. The same hand writes the contract. Only the receipt is always legible. */
final class BoulTag {
    private BoulTag() {}
    private static final Pattern NUMBER = Pattern.compile("[0-9]+");

    static Component read(BoulMarket.Page page, int index, boolean close) {
        var card = page.cards().get(index);
        return card.available() ? written(page,index,close,card.tag()) : Component.literal(card.tag());
    }

    static Component written(BoulMarket.Page page, int index, boolean close, String words) {
        var mc = Minecraft.getInstance();
        var reader = mc.player;
        if (page.lens() || reader == null || mc.level == null || reader.isCreative() || reader.isSpectator())
            return Component.literal(words);
        var at = new Vec3(EmporiumLayout.x(index),64.66,EmporiumLayout.z(index));
        BlockPos pos = page.focus()==BoulMarket.SURGERY ? reader.blockPosition() : BlockPos.containing(at);
        double distance = close ? 0 : reader.getEyePosition().distanceTo(at);
        if (reader.isShiftKeyDown() && FightSync.clientHas(ReadingPerks.SQUINT)) distance /= 2;
        int reading = Math.max(Reading.level(),ReadingPerks.lentLevel(pos));
        double clarity = Legibility.sign(reading,distance,mc.level.getMaxLocalRawBrightness(pos.above()),false);
        String text = Figures.line(words,Senses.precision());
        var heard = page.script();
        var ink = TongueText.written(Component.literal(text),heard);
        var digits = Tongues.get(heard.tongue()).filter(t -> heard.known() < Tongue.FIGURES)
                .flatMap(TongueScripts::numerals).orElse(null);
        if (clarity >= 1 && digits == null) return ink;
        var result = Component.empty();
        ink.visit((style,run) -> {
            String letters = Legibility.read(run,clarity);
            var matcher = NUMBER.matcher(letters);
            int end = 0;
            while (digits != null && matcher.find()) {
                result.append(Component.literal(letters.substring(end,matcher.start())).withStyle(style));
                result.append(Component.literal(digits.figure(Long.parseLong(matcher.group())))
                        .withStyle(s -> s.withFont(ResourceLocation.parse(digits.lineFont()))));
                end = matcher.end();
            }
            result.append(Component.literal(letters.substring(end)).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }
}
