package com.modpackguide.integration.guideme;

import com.modpackguide.integration.context.ContextRegistry;
import com.modpackguide.integration.context.GuideContext;
import com.modpackguide.integration.context.GuideLookup;
import guideme.Guide;
import guideme.Guides;
import guideme.PageAnchor;
import guideme.compiler.ParsedGuidePage;
import guideme.indices.ItemIndex;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Навигация GuideME по игровому контексту (вызывается только на клиенте:
 * страницы книги существуют на клиенте).
 *
 * <p>Порядок разрешения:</p>
 * <ol>
 *   <li>GuideME {@code ItemIndex} — страницы, объявившие предмет в frontmatter {@code item_ids};</li>
 *   <li>data-driven правила {@link ContextRegistry} (item/block/recipe/machine/namespace);</li>
 *   <li>{@code default_section} — тематический раздел книги;</li>
 *   <li>{@link GuideLookup#NONE} — объект без документации: сообщение, без краша.</li>
 * </ol>
 *
 * <p>GuideME подключается опционально: его классы загружаются только после проверки
 * {@link #isGuideMeLoaded()}, поэтому отсутствие мода не даёт ClassNotFoundException.</p>
 */
public final class GuideNavigator {

    public static final Identifier BOOK_ID = Identifier.fromNamespaceAndPath("modpack_guide", "book");

    private static final Logger LOGGER = Logger.getLogger("modpack_guide");

    private GuideNavigator() {}

    public static boolean isGuideMeLoaded() {
        return ModList.get().isLoaded("guideme");
    }

    /** Разрешённая цель: результат сопоставления + точный якорь страницы GuideME + исходный контекст. */
    public record Resolved(GuideLookup lookup, PageAnchor anchor, GuideContext context) {}

    /** Открыть корень книги (страница по умолчанию GuideME). */
    public static void openBook(Player player) {
        if (!requireGuideMe(player)) {
            return;
        }
        try {
            guideme.GuidesCommon.openGuide(player, BOOK_ID);
        } catch (Throwable t) {
            LOGGER.log(Level.WARNING, "Failed to open guide book", t);
        }
    }

    /**
     * Полный контекстный конвейер: разрешить контекст в страницу, открыть её и
     * отправить игроку транслируемое сообщение о результате.
     */
    public static GuideLookup openContext(Player player, GuideContext ctx) {
        if (FMLEnvironment.getDist() != Dist.CLIENT) {
            LOGGER.warning("openContext called outside the client dist; navigation requires the client");
            return GuideLookup.NONE;
        }
        if (!requireGuideMe(player)) {
            return GuideLookup.NONE;
        }
        Optional<Resolved> resolved = resolveDetailed(ctx);
        if (resolved.isEmpty()) {
            message(player, "modpack_guide.no_page", ctx.display());
            LOGGER.info("Guide navigation: no page for " + ctx.display());
            return GuideLookup.NONE;
        }
        Resolved target = resolved.get();
        if (!openResolved(player, target)) {
            message(player, "modpack_guide.no_page", ctx.display());
            LOGGER.warning("Guide navigation: failed to open " + target.lookup());
            return GuideLookup.NONE;
        }
        announceOpened(player, target);
        return target.lookup();
    }

    /** Транслируемое сообщение об открытии (используется и кнопкой EMI). */
    public static void announceOpened(Player player, Resolved target) {
        GuideLookup lookup = target.lookup();
        if (lookup.kind() == GuideLookup.Kind.SECTION) {
            message(player, "modpack_guide.opened_section", target.context().display(), lookup.pagePath());
        } else {
            message(player, "modpack_guide.opened_page", lookup.pagePath());
        }
        LOGGER.info("Guide navigation: " + target.context().display() + " -> " + lookup.pagePath()
                + " (" + lookup.matchedBy() + ", " + lookup.kind() + ")");
    }

    /**
     * Разрешить контекст в существующую страницу книги (без открытия).
     * EMI-декоратор использует это, чтобы кнопка появлялась только при реально
     * существующей странице.
     */
    public static GuideLookup resolve(GuideContext ctx) {
        return resolveDetailed(ctx).map(Resolved::lookup).orElse(GuideLookup.NONE);
    }

    /** Как {@link #resolve}, но с точным якорем страницы для последующего открытия. */
    public static Optional<Resolved> resolveDetailed(GuideContext ctx) {
        if (ctx == null || !isGuideMeLoaded()) {
            return Optional.empty();
        }
        // 1. Точное совпадение предмета из frontmatter item_ids (собственный механизм GuideME).
        if (ctx.objectId() != null) {
            Optional<PageAnchor> indexed = itemIndex(ctx.objectId());
            if (indexed.isPresent()) {
                PageAnchor anchor = indexed.get();
                GuideLookup lookup = GuideLookup.page(
                        pageFileName(anchor.pageId()).orElse(anchor.pageId().toString()), "item-index");
                return Optional.of(new Resolved(lookup, anchor, ctx));
            }
        }
        // 2. Data-driven правила.
        GuideLookup lookup = ContextRegistry.getInstance().resolve(ctx);
        if (!lookup.found()) {
            return Optional.empty();
        }
        // 3. Целевая страница должна существовать в книге; иначе — раздел по умолчанию.
        Optional<PageAnchor> anchor = pageAnchor(lookup.pagePath());
        if (anchor.isPresent()) {
            return Optional.of(new Resolved(lookup, anchor.get(), ctx));
        }
        LOGGER.warning("Guide context target page missing from the book: " + lookup.pagePath()
                + " (matched by " + lookup.matchedBy() + ")");
        String fallback = ContextRegistry.getInstance().defaultSection();
        if (fallback != null) {
            Optional<PageAnchor> fallbackAnchor = pageAnchor(fallback);
            if (fallbackAnchor.isPresent()) {
                return Optional.of(new Resolved(
                        GuideLookup.section(fallback, "page-missing-fallback"), fallbackAnchor.get(), ctx));
            }
        }
        return Optional.empty();
    }

    /** Открыть уже разрешённую цель. false — страница недоступна/GuideME не установлен. */
    public static boolean openResolved(Player player, Resolved target) {
        if (target == null || !target.lookup().found() || !requireGuideMe(player)) {
            return false;
        }
        try {
            guideme.GuidesCommon.openGuide(player, BOOK_ID, target.anchor());
            return true;
        } catch (Throwable t) {
            LOGGER.log(Level.WARNING, "Failed to open guide page " + target.lookup().pagePath(), t);
            return false;
        }
    }

    /** Прямое открытие страницы по пути относительно корня книги. */
    public static boolean openPage(Player player, String relPath) {
        if (!requireGuideMe(player)) {
            return false;
        }
        Optional<PageAnchor> anchor = pageAnchor(relPath);
        if (anchor.isEmpty()) {
            message(player, "modpack_guide.no_page", relPath);
            LOGGER.warning("Guide page not found: " + relPath);
            return false;
        }
        try {
            guideme.GuidesCommon.openGuide(player, BOOK_ID, anchor.get());
            message(player, "modpack_guide.opened_page", relPath);
            return true;
        } catch (Throwable t) {
            LOGGER.log(Level.WARNING, "Failed to open guide page " + relPath, t);
            return false;
        }
    }

    /** Поиск страницы книги по пути относительно корня книги ({@code industrial.md}). */
    public static Optional<Identifier> findPage(String relPath) {
        if (relPath == null || !isGuideMeLoaded()) {
            return Optional.empty();
        }
        try {
            Guide guide = Guides.getById(BOOK_ID);
            if (guide == null) {
                return Optional.empty();
            }
            String suffix = "/" + relPath;
            Identifier first = null;
            int matches = 0;
            for (ParsedGuidePage page : guide.getPages()) {
                Identifier id = page.getId();
                String path = id.getPath();
                if (path.equals(relPath) || path.endsWith(suffix)) {
                    matches++;
                    if (first == null) {
                        first = id;
                    }
                }
            }
            if (matches > 1) {
                LOGGER.warning("Ambiguous guide page path '" + relPath + "': " + matches + " matches, using " + first);
            }
            return Optional.ofNullable(first);
        } catch (Throwable t) {
            // Pages not loaded yet (ранний этап загрузки) — не крашим.
            LOGGER.log(Level.FINE, "Guide pages not available yet for " + relPath, t);
            return Optional.empty();
        }
    }

    public static Optional<PageAnchor> pageAnchor(String relPath) {
        return findPage(relPath).map(PageAnchor::page);
    }

    /** GuideME ItemIndex: страница, объявившая предмет в frontmatter {@code item_ids}. */
    public static Optional<PageAnchor> itemIndex(Identifier itemId) {
        if (itemId == null || !isGuideMeLoaded()) {
            return Optional.empty();
        }
        try {
            Guide guide = Guides.getById(BOOK_ID);
            if (guide == null) {
                return Optional.empty();
            }
            ItemIndex index = guide.getIndex(ItemIndex.class);
            if (index == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(index.get(itemId));
        } catch (Throwable t) {
            LOGGER.log(Level.FINE, "Item index not available yet for " + itemId, t);
            return Optional.empty();
        }
    }

    /** Имя файла страницы из её идентификатора (для сообщений и логов). */
    public static Optional<String> pageFileName(Identifier pageId) {
        if (pageId == null) {
            return Optional.empty();
        }
        String path = pageId.getPath();
        int cut = path.lastIndexOf('/');
        return Optional.of(cut < 0 ? path : path.substring(cut + 1));
    }

    private static boolean requireGuideMe(Player player) {
        if (FMLEnvironment.getDist() != Dist.CLIENT) {
            LOGGER.warning("Guide navigation requires the client dist");
            return false;
        }
        if (!isGuideMeLoaded()) {
            if (player != null) {
                message(player, "modpack_guide.no_guideme");
            }
            LOGGER.warning("GuideME is not installed; guide navigation disabled");
            return false;
        }
        return player != null;
    }

    private static void message(Player player, String key, Object... args) {
        if (player == null) {
            return;
        }
        // 26.x: TranslatableContents принимает только Component/Number/Boolean/String —
        // всё прочее приводим к строке, чтобы сообщение не бросало IllegalArgumentException.
        Object[] safe = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            safe[i] = (arg instanceof String || arg instanceof Number || arg instanceof Boolean
                    || arg instanceof Component) ? arg : String.valueOf(arg);
        }
        player.sendSystemMessage(Component.translatable(key, safe));
    }
}
