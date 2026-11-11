package com.modpackguide.integration.emi;

import com.modpackguide.integration.context.GuideContext;
import com.modpackguide.integration.guideme.GuideNavigator;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeDecorator;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.logging.Logger;
import net.minecraft.resources.Identifier;

/**
 * Точка расширения EMI ({@link EmiRecipeDecorator}): добавляет кнопку «Открыть руководство»
 * на отображение рецепта.
 *
 * <p>Кнопка появляется только тогда, когда контекст рецепта разрешается в реально
 * существующую страницу книги; для неописанных рецептов кнопки нет (нет и крашей).
 * Замечание: EMI показывает декораторы рецептов только при включённой опции
 * {@code dev.show-recipe-decorators} в config/emi.json (по умолчанию она включена
 * в dev-среде). Основные пользовательские пути — команда {@code /modpackguide open}
 * и клавиша H — от неё не зависят.</p>
 */
public final class GuideRecipeDecorator implements EmiRecipeDecorator {

    private static final Logger LOGGER = Logger.getLogger("modpack_guide");

    /** Вне области рецепта слева: колонка кнопок EMI (x = -17), верхняя позиция. */
    private static final int BUTTON_X = -17;
    private static final int BUTTON_Y = 0;

    @Override
    public void decorateRecipe(EmiRecipe recipe, WidgetHolder widgets) {
        try {
            if (recipe == null || widgets == null) {
                return;
            }
            GuideContext ctx = contextFor(recipe);
            GuideNavigator.Resolved resolved = GuideNavigator.resolveDetailed(ctx).orElse(null);
            if (resolved == null) {
                // Страницы для этого рецепта нет — кнопку не добавляем.
                LOGGER.info("EMI decorator: no page for recipe " + recipe.getId()
                        + " (ctx=" + ctx.display() + ") — button skipped");
                return;
            }
            widgets.add(new GuideRecipeButton(BUTTON_X, BUTTON_Y, resolved));
            LOGGER.info("EMI decorator: button added for recipe " + recipe.getId()
                    + " -> " + resolved.lookup().pagePath() + " at (" + BUTTON_X + "," + BUTTON_Y + ")");
        } catch (Throwable t) {
            // Декоратор не должен ломать отображение рецепта в EMI.
            LOGGER.warning("Failed to decorate recipe display: " + t);
        }
    }

    /** Контекст рецепта: идентификатор рецепта, выходной предмет, категория = тип машины. */
    static GuideContext contextFor(EmiRecipe recipe) {
        Identifier recipeId = recipe.getId();
        Identifier output = null;
        var outputs = recipe.getOutputs();
        if (outputs != null && !outputs.isEmpty() && outputs.get(0) != null) {
            output = outputs.get(0).getId();
        }
        String category = recipe.getCategory() != null ? recipe.getCategory().getId().toString() : null;
        return GuideContext.recipe(recipeId, output, category);
    }
}
