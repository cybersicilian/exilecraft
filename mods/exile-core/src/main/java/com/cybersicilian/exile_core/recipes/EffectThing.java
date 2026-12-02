package com.cybersicilian.exile_core.recipes;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;

/** A status effect, looked up like any thing: what gives it, and what it does. */
public record EffectThing(Holder.Reference<MobEffect> effect) implements Thing {
    private static final String KEY = "effect:";

    static Stream<Thing> all() { return BuiltInRegistries.MOB_EFFECT.holders().map(EffectThing::new); }

    @Nullable
    static Thing byKey(String key) {
        ResourceLocation id = key.startsWith(KEY) ? ResourceLocation.tryParse(key.substring(KEY.length())) : null;
        return id == null ? null : BuiltInRegistries.MOB_EFFECT.getHolder(id).map(EffectThing::new).orElse(null);
    }

    /** What it does, where its mod or another says. */
    @Nullable
    public Component says() {
        for (String end : new String[] {".description", ".desc"}) {
            String key = effect.value().getDescriptionId() + end;
            if (I18n.exists(key)) return Component.translatable(key);
        }
        return null;
    }

    @Override
    public String key() { return KEY + id(); }

    @Override
    public ResourceLocation id() { return effect.key().location(); }

    @Override
    public Component name() { return effect.value().getDisplayName(); }

    @Override
    public List<Component> tooltip() {
        List<Component> out = new ArrayList<>();
        out.add(name().copy().withStyle(effect.value().getCategory().getTooltipFormatting()));
        Component says = says();
        if (says != null) out.add(says.copy().withStyle(ChatFormatting.GRAY));
        return out;
    }

    @Override
    public Stream<ResourceLocation> tags() { return effect.tags().map(TagKey::location); }

    @Override
    public long amount() { return 1; }

    @Override
    public Thing times(long amount) { return this; }

    @Override
    public void draw(GuiGraphics g, int x, int y) { g.blit(x, y, 0, 16, 16, Minecraft.getInstance().getMobEffectTextures().get(effect)); }
}
