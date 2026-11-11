package com.modpackguide.integration.emi;

import com.modpackguide.integration.guideme.GuideNavigator;
import dev.emi.emi.api.widget.ButtonWidget;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Кнопка «Открыть руководство» на отображении рецепта EMI.
 *
 * <p>Текстура мода: 12×36 (обычное / наведённое / отключённое состояние).</p>
 */
public final class GuideRecipeButton extends ButtonWidget {

    public static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("modpack_guide", "textures/gui/guide_button.png");

    private final GuideNavigator.Resolved target;

    public GuideRecipeButton(int x, int y, GuideNavigator.Resolved target) {
        super(x, y, 12, 12, 0, 0, TEXTURE, () -> true, (mouseX, mouseY, button) -> click(target));
        this.target = target;
    }

    private static void click(GuideNavigator.Resolved target) {
        Player player = Minecraft.getInstance().player;
        if (player != null && GuideNavigator.openResolved(player, target)) {
            GuideNavigator.announceOpened(player, target);
        }
    }

    @Override
    public List<ClientTooltipComponent> getTooltip(int mouseX, int mouseY) {
        Component text = Component.translatable("modpack_guide.open_guide")
                .append(" (" + target.lookup().pagePath() + ")");
        return List.of(ClientTooltipComponent.create(text.getVisualOrderText()));
    }
}
