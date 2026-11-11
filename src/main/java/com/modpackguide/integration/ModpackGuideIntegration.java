package com.modpackguide.integration;

import java.util.logging.Logger;
import net.neoforged.fml.common.Mod;

// port-26.1.2: net.minecraftforge → net.neoforged (ловушки AGENTS.md), логгер — JUL.
// Клиентские обработчики (команды, клавиша, EMI) вынесены в классы с
// @EventBusSubscriber(value = Dist.CLIENT): на dedicated server они не загружаются.
@Mod(ModpackGuideIntegration.MODID)
public class ModpackGuideIntegration {

    public static final String MODID = "modpack_guide";

    private static final Logger LOGGER = Logger.getLogger("modpack_guide");

    public ModpackGuideIntegration() {
        LOGGER.info("Modpack Guide Integration initialized (context registry + GuideME/EMI navigation).");
    }
}
