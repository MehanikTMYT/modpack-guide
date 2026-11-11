package com.modpackguide.integration.guideme;

import guideme.GuidesCommon;
import guideme.PageAnchor;
import java.util.logging.Logger;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

// port-26.1.2: фактический API guideme-26.1.10 (javap):
// GuidesCommon.openGuide(Player, Identifier[, PageAnchor]); PageAnchor.parse(String)
public final class GuideMEAdapter {
    private static final Logger LOGGER = Logger.getLogger("modpack_guide");
    public static final Identifier BOOK_ID = Identifier.fromNamespaceAndPath("modpack_guide", "book");

    private GuideMEAdapter() {}

    public static void openBook(Player player) {
        GuidesCommon.openGuide(player, BOOK_ID);
    }

    public static void openPage(Player player, String path) {
        PageAnchor anchor = PageAnchor.parse(path);
        GuidesCommon.openGuide(player, BOOK_ID, anchor);
    }

    /** Мост из описания квеста: текст вида "modpack_guide:<page>". */
    public static void openGuidePageFromText(String text) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            LOGGER.warning("No player to open guide");
            return;
        }
        String path = text.trim();
        try {
            PageAnchor anchor = PageAnchor.parse(path);
            GuidesCommon.openGuide(player, BOOK_ID, anchor);
        } catch (Exception e) {
            LOGGER.warning("Cannot open guide page: " + path + " (" + e.getMessage() + ")");
        }
    }
}
