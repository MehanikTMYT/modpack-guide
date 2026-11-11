package com.modpackguide.integration.context;

/**
 * Результат сопоставления игрового контекста со страницей книги.
 *
 * @param kind      PAGE — точная страница; SECTION — тематический раздел книги;
 *                  NONE — документации нет (корректное поведение без краша)
 * @param pagePath  путь страницы относительно корня книги (например {@code industrial.md}),
 *                  для NONE — null
 * @param matchedBy источник решения: {@code item-index}, {@code rule:N}, {@code default-section},
 *                  {@code page-missing-fallback}, {@code none}
 */
public record GuideLookup(Kind kind, String pagePath, String matchedBy) {

    public enum Kind {
        PAGE,
        SECTION,
        NONE
    }

    public static final GuideLookup NONE = new GuideLookup(Kind.NONE, null, "none");

    public boolean found() {
        return kind != Kind.NONE;
    }

    public static GuideLookup page(String pagePath, String matchedBy) {
        return new GuideLookup(Kind.PAGE, pagePath, matchedBy);
    }

    public static GuideLookup section(String sectionPath, String matchedBy) {
        return new GuideLookup(Kind.SECTION, sectionPath, matchedBy);
    }
}
