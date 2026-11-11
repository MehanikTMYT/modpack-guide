package com.modpackguide.integration.client;

import com.modpackguide.integration.context.GuideContext;
import com.modpackguide.integration.guideme.GuideNavigator;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import java.util.List;
import java.util.logging.Logger;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Действия навигации с участием EMI. Класс загружается только при установленном EMI
 * (все вызовы закрыты проверкой {@code ModList.isLoaded("emi")}).
 *
 * <p>Используются только публичные API EMI: {@link EmiApi#getHoveredStack},
 * {@link EmiApi#isSearchFocused}, {@link EmiApi#displayRecipes},
 * {@link EmiApi#getRecipeManager}. Миксины EMI не используются.</p>
 */
public final class EmiGuideActions {

    private static final Logger LOGGER = Logger.getLogger("modpack_guide");

    private EmiGuideActions() {}

    /** Клавиша «открыть руководство»: предмет/рецепт под курсором в интерфейсе EMI. */
    public static void openForHoveredStack() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }
        try {
            if (EmiApi.isSearchFocused()) {
                // Не перехватываем ввод, пока игрок печатает в поиске EMI.
                return;
            }
            EmiStackInteraction hovered = EmiApi.getHoveredStack(false);
            if (hovered == null || hovered.isEmpty()) {
                player.sendSystemMessage(Component.translatable("modpack_guide.no_stack"));
                return;
            }
            GuideContext ctx = contextFromHover(hovered);
            if (ctx == null) {
                player.sendSystemMessage(Component.translatable("modpack_guide.no_stack"));
                return;
            }
            GuideNavigator.openContext(player, ctx);
        } catch (Throwable t) {
            LOGGER.warning("Failed to open guide for hovered stack: " + t);
        }
    }

    private static GuideContext contextFromHover(EmiStackInteraction hovered) {
        EmiRecipe recipe = hovered.getRecipeContext();
        if (recipe != null) {
            Identifier output = null;
            List<EmiStack> outputs = recipe.getOutputs();
            if (outputs != null && !outputs.isEmpty() && outputs.get(0) != null) {
                output = outputs.get(0).getId();
            }
            String category = recipe.getCategory() != null ? recipe.getCategory().getId().toString() : null;
            return GuideContext.recipe(recipe.getId(), output, category);
        }
        EmiIngredient ingredient = hovered.getStack();
        if (ingredient == null || ingredient.getEmiStacks().isEmpty()) {
            return null;
        }
        Identifier id = ingredient.getEmiStacks().get(0).getId();
        if (id == null) {
            return null;
        }
        Identifier blockId = BuiltInRegistries.BLOCK.getOptional(id).isPresent() ? id : null;
        return new GuideContext(id, blockId, null, null);
    }

    /** {@code /modpackguide recipes <id>}: открыть экран рецептов EMI для предмета. */
    public static int showRecipesFor(Item item) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return 0;
        }
        try {
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty()) {
                return 0;
            }
            EmiStack emiStack = EmiStack.of(stack);
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            boolean hasRecipes = !EmiApi.getRecipeManager().getRecipesByOutput(emiStack).isEmpty();
            if (!hasRecipes) {
                player.sendSystemMessage(Component.translatable("modpack_guide.no_recipes", itemId.toString()));
                return 0;
            }
            EmiApi.displayRecipes(emiStack);
            player.sendSystemMessage(Component.translatable("modpack_guide.recipes_for", itemId.toString()));
            return 1;
        } catch (Throwable t) {
            LOGGER.warning("Failed to display EMI recipes: " + t);
            return 0;
        }
    }
}
