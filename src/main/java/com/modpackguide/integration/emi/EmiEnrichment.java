package com.modpackguide.integration.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import java.util.logging.Logger;

/**
 * Точка входа EMI (аннотация {@link EmiEntrypoint} — EMI сканирует ей моды сам).
 * Класс загружается только при установленном EMI (клиент), поэтому на dedicated server
 * его нет в classloading-графе.
 *
 * <p>Регистрируется только поддерживаемая точка расширения {@link GuideRecipeDecorator}
 * (EmiRecipeDecorator). Исходники EMI не изменяются, миксины не используются.</p>
 */
@EmiEntrypoint
public class EmiEnrichment implements EmiPlugin {

    private static final Logger LOGGER = Logger.getLogger("modpack_guide");

    @Override
    public void register(EmiRegistry registry) {
        // На dedicated server EMI не строит клиентские экраны: декоратор не регистрируем,
        // чтобы не загружать client-only классы (Guard дистанции, ловушка AGENTS.md №11).
        if (net.neoforged.fml.loading.FMLEnvironment.getDist() != net.neoforged.api.distmarker.Dist.CLIENT) {
            LOGGER.info("Modpack Guide: EMI plugin skipped on dedicated server");
            return;
        }
        registry.addRecipeDecorator(new GuideRecipeDecorator());
        LOGGER.info("Modpack Guide: EMI recipe decorator registered");
    }
}
