package com.modpackguide.integration.context;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/**
 * Одно правило data-driven соответствия: набор условий (все обязательные из указанных
 * должны совпасть) и цель — точная страница ({@code page}) или тематический раздел ({@code section}).
 *
 * <p>Значения каждого ключа — строка или массив строк. Поддерживается маска {@code *}
 * в конце значения ({@code modern_industrialization:*}). Формат описан в
 * {@code docs/CONTEXT_MAPPING_FORMAT.md}.</p>
 */
public final class ContextRule {

    private final List<String> items;
    private final List<String> blocks;
    private final List<String> recipes;
    private final List<String> machines;
    private final List<String> namespaces;
    private final String page;
    private final String section;
    private final String note;

    private ContextRule(List<String> items, List<String> blocks, List<String> recipes,
                        List<String> machines, List<String> namespaces,
                        String page, String section, String note) {
        this.items = items;
        this.blocks = blocks;
        this.recipes = recipes;
        this.machines = machines;
        this.namespaces = namespaces;
        this.page = page;
        this.section = section;
        this.note = note;
    }

    /** Разбор JSON-объекта правила; бросает {@link IllegalArgumentException} при некорректной записи. */
    public static ContextRule fromJson(JsonObject obj) {
        List<String> items = strings(obj, "item");
        List<String> blocks = strings(obj, "block");
        List<String> recipes = strings(obj, "recipe");
        List<String> machines = strings(obj, "machine");
        List<String> namespaces = strings(obj, "namespace");
        if (items.isEmpty() && blocks.isEmpty() && recipes.isEmpty() && machines.isEmpty() && namespaces.isEmpty()) {
            throw new IllegalArgumentException("rule has no conditions (item/block/recipe/machine/namespace)");
        }
        String page = optionalString(obj, "page");
        String section = optionalString(obj, "section");
        if (page == null && section == null) {
            throw new IllegalArgumentException("rule has no target (page or section)");
        }
        String note = optionalString(obj, "note");
        return new ContextRule(items, blocks, recipes, machines, namespaces, page, section, note);
    }

    /** Все указанные в правиле измерения должны совпасть с контекстом. */
    public boolean matches(GuideContext ctx) {
        return matchesValue(items, ctx.objectId() == null ? null : ctx.objectId().toString())
                && matchesValue(blocks, ctx.blockId() == null ? null : ctx.blockId().toString())
                && matchesValue(recipes, ctx.recipeId() == null ? null : ctx.recipeId().toString())
                && matchesValue(machines, ctx.machineType())
                && matchesValue(namespaces, ctx.namespace());
    }

    private static boolean matchesValue(List<String> patterns, String value) {
        if (patterns.isEmpty()) {
            return true; // измерение не участвует в правиле
        }
        if (value == null) {
            return false;
        }
        for (String pattern : patterns) {
            if (pattern.endsWith("*")) {
                if (value.startsWith(pattern.substring(0, pattern.length() - 1))) {
                    return true;
                }
            } else if (pattern.equals(value)) {
                return true;
            }
        }
        return false;
    }

    public boolean isPageRule() {
        return page != null;
    }

    public String target() {
        return page != null ? page : section;
    }

    public String describe() {
        StringBuilder sb = new StringBuilder("rule[");
        sb.append("item=").append(items);
        sb.append(" block=").append(blocks);
        sb.append(" recipe=").append(recipes);
        sb.append(" machine=").append(machines);
        sb.append(" namespace=").append(namespaces);
        sb.append("] -> ").append(target());
        if (note != null) {
            sb.append(" (").append(note).append(')');
        }
        return sb.toString();
    }

    private static List<String> strings(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            out.add(el.getAsString());
        } else if (el.isJsonArray()) {
            JsonArray arr = el.getAsJsonArray();
            for (JsonElement item : arr) {
                if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException(key + " entries must be strings");
                }
                out.add(item.getAsString());
            }
        } else {
            throw new IllegalArgumentException(key + " must be a string or an array of strings");
        }
        for (String value : out) {
            if (value.isBlank()) {
                throw new IllegalArgumentException(key + " contains a blank value");
            }
        }
        return List.copyOf(out);
    }

    private static String optionalString(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(key + " must be a string");
        }
        String value = el.getAsString();
        return value.isBlank() ? null : value;
    }
}
