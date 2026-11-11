# Формат контекстных соответствий (guide_context/mappings.json)

Файл: `assets/modpack_guide/guide_context/mappings.json` (ресурсы мода, classpath).
Читается общим ядром `com.modpackguide.integration.context.ContextRegistry` одинаково
на клиенте и на выделенном сервере; для добавления записи Java-код менять не нужно.

## Структура

```json
{
  "version": 1,
  "default_section": "index.md",
  "comment": "произвольный текст, игнорируется",
  "rules": [
    { "note": "произвольное пояснение, игнорируется",
      "item":    "modern_industrialization:iron_hammer",
      "page":    "mi_machines.md" },
    { "namespace": ["ae2", "appliedenergistics2"],
      "section": "storage.md" }
  ]
}
```

- **`default_section`** — страница-раздел, открываемая, когда ни одно правило не совпало
  («предложить тематический раздел книги»). Если и её нет — результат `NONE`
  (объект без документации: сообщение, без краша).
- **`rules`** — упорядоченный список; **побеждает первое совпавшее правило**.

## Условия правила (ключ → измерение контекста)

| Ключ | Совпадает с | Пример |
|---|---|---|
| `item` | идентификатор предмета (или жидкости из EMI-стека) | `ae2:fluix_crystal` |
| `block` | идентификатор блока (если предмет — BlockItem, блок определяется автоматически) | `farmersdelight:cooking_pot` |
| `recipe` | идентификатор рецепта (контекст пришёл из рецепта EMI) | `farmersdelight:cooking/cooked_rice` |
| `machine` | тип машины (для рецептов — идентификатор EMI-категории/recipe type) | `modern_industrialization:mixer` |
| `namespace` | namespace мода первого заполненного идентификатора | `ae2` |

Правило может содержать несколько ключей — **все указанные условия обязаны совпасть (AND)**.
Значение — строка или массив строк; поддерживается маска `*` только в конце значения
(`modern_industrialization:*`, `farmersdelight:cooking/*`).

## Цель правила (ровно один ключ)

- **`page`** — точная страница книги (путь относительно корня книги, например `mi_machines.md`);
- **`section`** — тематический раздел (например `industrial.md`).

## Порядок разрешения контекста (GuideNavigator)

1. **GuideME ItemIndex** — страница, объявившая предмет в frontmatter `item_ids`
   (собственный data-driven механизм GuideME; приоритетнее правил).
2. **Правила mappings.json** — первое совпавшее.
3. **`default_section`** — тематический раздел.
4. **`NONE`** — сообщение «нет страницы», без краша.

Цель из `page`/`section` обязана существовать в книге: если файла нет, ядро логирует
предупреждение и открывает `default_section` (`matchedBy = page-missing-fallback`).
Каждый результат содержит `matchedBy` (`item-index`, `rule:N`, `default-section`,
`page-missing-fallback`) — он пишется в лог строки
`Guide navigation: <контекст> -> <страница> (<источник>, <тип>)`.

## Добавление записи (чек-лист)

1. Создайте/выберите страницу книги (`resourcepack/assets/modpack_guide/guides/modpack_guide/book/...`,
   ru-перевод в `_ru_ru/`); для предмета можно объявить `item_ids` прямо во frontmatter
   страницы — это полноценная альтернатива правилу `item`.
2. Добавьте правило в `mappings.json` (порядок: точные правила раньше общих namespace).
3. Прогоните `python3 scripts/build.py` — он проверяет, что цель правила существует
   в книге, `item_ids` — валидные идентификаторы, а локализации en/ru совпадают.
4. `./gradlew build`, клиентский QA: `/modpackguide open <id>` должен открыть страницу.

## Проверка в игре

- `/modpackguide open <id>` — открыть страницу для предмета/блока (клиентская команда);
- `/modpackguide page <путь>` — прямое открытие страницы;
- `/modpackguide recipes <id>` — рецепты предмета в EMI (её же использует ссылка
  `<CommandLink>` на страницах книги);
- клавиша **H** (категория «Modpack Guide», переназначаемая) — страница для предмета/рецепта
  под курсором в интерфейсе EMI;
- кнопка на отображении рецепта EMI (видна при включённой опции EMI
  `dev.show-recipe-decorators`, по умолчанию включённой в dev-среде).
