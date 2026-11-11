package com.modpackguide.integration.client;

import com.modpackguide.integration.context.GuideContext;
import com.modpackguide.integration.context.GuideLookup;
import com.modpackguide.integration.guideme.GuideNavigator;
import java.util.Optional;
import java.util.logging.Logger;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * Клиентские действия навигации (без зависимостей от EMI): используются командами
 * {@code /modpackguide open|page} и клавишей, когда EMI не установлен.
 */
public final class GuideActions {

    private static final Logger LOGGER = Logger.getLogger("modpack_guide");

    private GuideActions() {}

    /** {@code /modpackguide open <id>}: открыть страницу для предмета/блока. */
    public static int openItem(Identifier id) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            LOGGER.warning("open command ignored: no player");
            return 0;
        }
        boolean knownItem = BuiltInRegistries.ITEM.getOptional(id).isPresent();
        boolean knownBlock = BuiltInRegistries.BLOCK.getOptional(id).isPresent();
        if (!knownItem && !knownBlock) {
            // Неизвестный предмет: сообщаем, но не крашимся — контекст всё равно
            // разрешается (namespace/default_section) или честно возвращает NONE.
            // 26.x: аргументы translatable — только String/Number/Boolean/Component.
            player.sendSystemMessage(Component.translatable("modpack_guide.unknown_item", id.toString()));
        }
        Identifier blockId = knownBlock ? id : null;
        GuideLookup lookup = GuideNavigator.openContext(player, new GuideContext(id, blockId, null, null));
        return lookup.found() ? 1 : 0;
    }

    /** {@code /modpackguide page <path>}: прямое открытие страницы книги. */
    public static int openPage(String relPath) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            LOGGER.warning("page command ignored: no player");
            return 0;
        }
        return GuideNavigator.openPage(player, relPath) ? 1 : 0;
    }

    /** {@code /modpackguide recipes <id>}: открыть рецепты предмета в EMI (если EMI есть). */
    public static int showRecipes(Identifier id) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            LOGGER.warning("recipes command ignored: no player");
            return 0;
        }
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) {
            player.sendSystemMessage(Component.translatable("modpack_guide.unknown_item", id.toString()));
            return 0;
        }
        if (!net.neoforged.fml.ModList.get().isLoaded("emi")) {
            player.sendSystemMessage(Component.translatable("modpack_guide.no_emi"));
            return 0;
        }
        return EmiGuideActions.showRecipesFor(item.get());
    }
}
