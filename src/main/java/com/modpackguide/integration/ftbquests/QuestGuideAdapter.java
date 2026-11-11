package com.modpackguide.integration.ftbquests;

import com.modpackguide.integration.guideme.GuideMEAdapter;
import dev.ftb.mods.ftbquests.api.FTBQuestsAPI;
import dev.ftb.mods.ftbquests.quest.BaseQuestFile;
import dev.ftb.mods.ftbquests.quest.Quest;
import java.util.logging.Logger;

// port-26.1.2: log4j/slf4j нет в compileOnly merged-jar → JUL; API FTBQuests фактический
// (javap: FTBQuestsAPI.api().getQuestFile(boolean) → BaseQuestFile.getQuest(long) → Quest)
public final class QuestGuideAdapter {
    private static final Logger LOGGER = Logger.getLogger("modpack_guide");

    private QuestGuideAdapter() {}

    public static void displayQuestDetails(String questId) {
        try {
            BaseQuestFile file = FTBQuestsAPI.api().getQuestFile(true);
            Quest quest = file.getQuest(Long.parseLong(questId));
            if (quest == null) {
                LOGGER.warning("Quest not found with ID: " + questId);
                return;
            }
            // путь гайда — в описании квеста: ожидаем "modpack_guide:<page>" (мягкая ошибка)
            for (var component : quest.getDescription()) {
                String text = component.getString();
                if (text != null && text.contains(":")) {
                    GuideMEAdapter.openGuidePageFromText(text);
                    return;
                }
            }
            LOGGER.warning("No guide reference in quest description: " + questId);
        } catch (NumberFormatException e) {
            LOGGER.warning("Quest id is not numeric: " + questId);
        } catch (Exception e) {
            // мягкая ошибка: квест/гайд недоступны — не крашим
            LOGGER.warning("Guide link failed: " + e.getMessage());
        }
    }
}
