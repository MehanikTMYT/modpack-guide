package com.modpackguide.integration.context;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Реестр контекстных соответствий: читает data-driven конфигурацию
 * {@code assets/modpack_guide/guide_context/mappings.json} из ресурсов мода (classpath),
 * поэтому одинаково доступен и на клиенте, и на выделенном сервере и не зависит от
 * ресурсных пакетов игрока.
 *
 * <p>Новая запись соответствия — это запись в JSON, Java-код менять не нужно.
 * Порядок правил значим: первое совпавшее правило выигрывает. Если ни одно правило
 * не совпало — используется {@code default_section} (тематический раздел книги),
 * а если и его нет — {@link GuideLookup#NONE} (объект без документации обрабатывается
 * без краша).</p>
 */
public final class ContextRegistry {

    public static final String RESOURCE_PATH = "/assets/modpack_guide/guide_context/mappings.json";

    private static final Logger LOGGER = Logger.getLogger("modpack_guide");
    private static ContextRegistry instance;

    private final List<ContextRule> rules;
    private final String defaultSection;

    private ContextRegistry(List<ContextRule> rules, String defaultSection) {
        this.rules = rules;
        this.defaultSection = defaultSection;
    }

    /** Ленивая загрузка; ошибка конфигурации не роняет мод — реестр становится пустым. */
    public static synchronized ContextRegistry getInstance() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    /** Перечитать конфигурацию (используется QA и может вызываться при переустановке ресурсов). */
    public static synchronized void reload() {
        instance = load();
    }

    private static ContextRegistry load() {
        try (InputStream in = ContextRegistry.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                LOGGER.warning("Guide context mappings not found: " + RESOURCE_PATH);
                return new ContextRegistry(List.of(), null);
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            List<ContextRule> rules = new ArrayList<>();
            JsonArray arr = root.has("rules") && root.get("rules").isJsonArray() ? root.getAsJsonArray("rules") : new JsonArray();
            int index = 0;
            for (JsonElement el : arr) {
                index++;
                try {
                    if (!el.isJsonObject()) {
                        throw new IllegalArgumentException("rule is not an object");
                    }
                    rules.add(ContextRule.fromJson(el.getAsJsonObject()));
                } catch (IllegalArgumentException e) {
                    LOGGER.log(Level.WARNING, "Skipping invalid guide context rule #" + index + ": " + e.getMessage());
                }
            }
            String defaultSection = null;
            if (root.has("default_section") && root.get("default_section").isJsonPrimitive()) {
                defaultSection = root.get("default_section").getAsString();
            }
            LOGGER.info("Guide context registry loaded: " + rules.size() + " rule(s), default section = " + defaultSection);
            return new ContextRegistry(List.copyOf(rules), defaultSection);
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to load guide context mappings, navigation will fall back to the book index", e);
            return new ContextRegistry(List.of(), null);
        }
    }

    /**
     * Разрешить контекст в цель. Страница из frontmatter {@code item_ids} (GuideME ItemIndex)
     * проверяется отдельно и приоритетнее — см. {@code GuideNavigator}.
     */
    public GuideLookup resolve(GuideContext ctx) {
        if (ctx == null) {
            return GuideLookup.NONE;
        }
        for (int i = 0; i < rules.size(); i++) {
            ContextRule rule = rules.get(i);
            try {
                if (rule.matches(ctx)) {
                    String matchedBy = "rule:" + i;
                    return rule.isPageRule()
                            ? GuideLookup.page(rule.target(), matchedBy)
                            : GuideLookup.section(rule.target(), matchedBy);
                }
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "Guide context rule #" + i + " failed for " + ctx.display(), e);
            }
        }
        if (defaultSection != null) {
            return GuideLookup.section(defaultSection, "default-section");
        }
        return GuideLookup.NONE;
    }

    public int ruleCount() {
        return rules.size();
    }

    public String defaultSection() {
        return defaultSection;
    }
}
