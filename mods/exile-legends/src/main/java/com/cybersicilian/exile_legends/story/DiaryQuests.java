package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.Diary;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The tracker's figure UUID is a portrait seed, and its one-year deadline is synthetic. Neither belongs in a diary. */
public final class DiaryQuests {
    private DiaryQuests() {}

    public static void collect(ServerPlayer player, Map<Ask, Diary.Line> tasks, List<Diary.Line> finished) {
        Map<String, Ask> story = new HashMap<>();
        for (Ask ask : tasks.keySet()) if (ask.kind() == Ask.Kind.UNDERTAKING) story.put(ask.id(), ask);
        if (story.isEmpty()) return;
        var data = StoryData.get(player.server);
        for (var run : data.runsOf(Characters.id(player))) {
            data.questline(run.questline()).ifPresent(q -> {
                for (var step : run.open(q)) {
                    Ask ask = story.get(Undertakings.key(run, step.at()));
                    if (ask == null) continue;
                    var entry = tasks.get(ask);
                    tasks.put(ask, new Diary.Line(entry.kind(), null, entry.day(), StoryText.title(q), entry.by(),
                            Component.literal(StoryText.patron(player.server, q)), entry.extra()));
                }
            });
        }
    }
}
