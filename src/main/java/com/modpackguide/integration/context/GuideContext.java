package com.modpackguide.integration.context;

import net.minecraft.resources.Identifier;

/**
 * Игровой контекст, по которому ищется справочная страница GuideME.
 *
 * <p>Все измерения опциональны: заполняет тот адаптер (команда, EMI, хоткей), который
 * инициировал навигацию. {@link #namespace()} выводится из первого заполненного
 * идентификатора и используется правилами с ключом {@code namespace}.</p>
 *
 * @param objectId    идентификатор предмета (или жидкости, если контекст пришёл из EMI-стека)
 * @param blockId     идентификатор блока, если предмет является BlockItem
 * @param recipeId    идентификатор рецепта, если контекст пришёл из рецепта EMI
 * @param machineType тип машины (например {@code modern_industrialization:mixer} —
 *                    идентификатор EMI-категории/recipe type); может быть null
 */
public record GuideContext(Identifier objectId, Identifier blockId, Identifier recipeId, String machineType) {

    public static GuideContext item(Identifier id) {
        return new GuideContext(id, null, null, null);
    }

    /** Контекст из рецепта EMI: идентификатор рецепта, выходной предмет и категория (тип машины). */
    public static GuideContext recipe(Identifier recipeId, Identifier outputItem, String category) {
        return new GuideContext(outputItem, null, recipeId, category);
    }

    public static GuideContext machine(String machineType) {
        return new GuideContext(null, null, null, machineType);
    }

    /** namespace мода: из предмета, иначе блока, иначе рецепта, иначе типа машины. */
    public String namespace() {
        if (objectId != null) {
            return objectId.getNamespace();
        }
        if (blockId != null) {
            return blockId.getNamespace();
        }
        if (recipeId != null) {
            return recipeId.getNamespace();
        }
        if (machineType != null) {
            int colon = machineType.indexOf(':');
            return colon > 0 ? machineType.substring(0, colon) : machineType;
        }
        return null;
    }

    /** Человекочитаемое представление для сообщений и логов. */
    public String display() {
        if (objectId != null) {
            return objectId.toString();
        }
        if (recipeId != null) {
            return recipeId.toString();
        }
        if (machineType != null) {
            return machineType;
        }
        return "<empty>";
    }
}
