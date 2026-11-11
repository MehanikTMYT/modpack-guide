package com.modpackguide.integration.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.modpackguide.integration.ModpackGuideIntegration;
import com.mojang.brigadier.context.CommandContext;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Клиентские команды (NeoForge client commands — выполняются локально, работают и на
 * выделенном сервере без нашей мод-команды):
 *
 * <ul>
 *   <li>{@code /modpackguide open <id>} — открыть справочную страницу для предмета/блока;</li>
 *   <li>{@code /modpackguide recipes <id>} — открыть рецепты предмета в EMI
 *       (эту же команду использует ссылка CommandLink на страницах книги);</li>
 *   <li>{@code /modpackguide page <path>} — прямое открытие страницы книги.</li>
 * </ul>
 *
 * <p>Ссылка CommandLink в GuideME вызывает {@code ClientPacketListener.sendCommand},
 * который NeoForge сначала передаёт в локальный клиентский диспетчер — поэтому
 * переход «страница руководства → EMI» работает без серверной части и без payload-сообщений.</p>
 */
@EventBusSubscriber(modid = ModpackGuideIntegration.MODID, value = Dist.CLIENT)
public final class ClientCommands {

    /** Подсказки: идентификаторы зарегистрированных предметов. */
    private static final SuggestionProvider<CommandSourceStack> ITEM_SUGGESTIONS =
            (context, builder) -> suggestItems(builder);

    private ClientCommands() {}

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("modpackguide")
                .then(Commands.literal("open")
                        .then(Commands.argument("id", IdentifierArgument.id())
                                .suggests(ITEM_SUGGESTIONS)
                                .executes(ctx -> GuideActions.openItem(IdentifierArgument.getId(ctx, "id")))))
                .then(Commands.literal("recipes")
                        .then(Commands.argument("id", IdentifierArgument.id())
                                .suggests(ITEM_SUGGESTIONS)
                                .executes(ctx -> GuideActions.showRecipes(IdentifierArgument.getId(ctx, "id")))))
                .then(Commands.literal("page")
                        .then(Commands.argument("path", StringArgumentType.greedyString())
                                .executes(ctx -> GuideActions.openPage(StringArgumentType.getString(ctx, "path")))));
        event.getDispatcher().register(root);
    }

    private static CompletableFuture<Suggestions> suggestItems(SuggestionsBuilder builder) {
        String remaining = builder.getRemaining().toLowerCase(java.util.Locale.ROOT);
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            String s = id.toString();
            if (s.toLowerCase(java.util.Locale.ROOT).startsWith(remaining)) {
                builder.suggest(s);
            }
        }
        return builder.buildFuture();
    }
}
