# QA_REPORT — Modpack Guide Integration (GuideME + EMI)

Дата: 2026-11-11 · Ветка: `integration` · Дерево: `/root/home/forks/modpack-guide`
Платформа: Minecraft 26.1.2, NeoForge 26.1.2.126, Java 25
Итоговый JAR: `build/libs/modpack-guide-0.1.0.jar`

## 1. Что реализовано (этапы задачи)

### Этап 1 — контекстное ядро (common-часть)
| Компонент | Файл | Назначение |
|---|---|---|
| `GuideContext` | `src/main/java/.../context/GuideContext.java` | измерения контекста: предмет/блок/рецепт/тип машины/namespace |
| `GuideLookup` | `context/GuideLookup.java` | результат: `PAGE` / `SECTION` / `NONE` + источник (`item-index`, `rule:N`, `default-section`, `page-missing-fallback`) |
| `ContextRule` | `context/ContextRule.java` | data-driven правило: условия AND, маска `*`, цель `page`\|`section` |
| `ContextRegistry` | `context/ContextRegistry.java` | чтение `assets/modpack_guide/guide_context/mappings.json` с classpath (работает и на клиенте, и на сервере), первый совпавший法则 побеждает |
| `GuideNavigator` | `guideme/GuideNavigator.java` | полный конвейер: ItemIndex (`item_ids`) → правила → `default_section` → NONE; открытие страницы; guard `ModList.isLoaded("guideme")` и dist-guard |

Порядок разрешения и формат описаны в **`docs/CONTEXT_MAPPING_FORMAT.md`**.
Новая запись соответствия — только JSON, Java не меняется; `scripts/build.py` статически
проверяет, что цель каждого правила существует в книге.

Разделение client/common: контекстное ядро — common; клиентские обработчики
(`client/*`, `emi/*`) вынесены в классы с `@EventBusSubscriber(value = Dist.CLIENT)`
(на dedicated server не загружаются — проверено smoke).

### Этап 2 — интеграция EMI
1. **Команда `/modpackguide open <id>`** (NeoForge client command, работает локально):
   предмет/блок → наиболее подходящая страница; для неизвестного id — сообщение
   `modpack_guide.unknown_item` + разрешение через namespace/default_section (без краша).
2. **Команда `/modpackguide recipes <id>`** — открывает рецепты предмета в EMI
   (`EmiApi.getRecipeManager().getRecipesByOutput` + `EmiApi.displayRecipes`);
   именно её используют ссылки `<CommandLink>` на страницах книги.
3. **Команда `/modpackguide page <path>`** — прямое открытие страницы.
4. **Клавиша H** (категория «Modpack Guide», `KeyConflictContext.GUI`, переназначаемая):
   предмет/рецепт под курсором в EMI → страница. Ловушка vanilla 26: `KeyMapping.click()`
   ставится только при закрытом экране, поэтому GUI-навигация реализована через
   `ScreenEvent.KeyPressed.Post` (срабатывает лишь когда экран не поглотил клавишу —
   ввод в поиске EMI/чате не перехватывается) + debounce400 мс от key-repeat.
5. **Кнопка «Открыть руководство» на отображении рецепта EMI** — поддерживаемая точка
   расширения `EmiRegistry.addRecipeDecorator` (исходники EMI не менялись, миксинов нет).
   Кнопка появляется только при реально существующей странице. Внимание: EMI показывает
   декораторы при опции `dev.show-recipe-decorators` (по умолчанию включена в dev-среде).
6. **Обратный переход страница → EMI**: `<CommandLink command="/modpackguide recipes …">`
   → `ClientPacketListener.sendCommand` → локальный клиентский диспетчер NeoForge →
   `EmiApi.displayRecipes`. Без серверной части, без payload, без миксинов.

Конфликты клавиш: H не задействована ни GuideME (G), ни EMI (R/U/A/Backspace/Shift/
Ctrl+O/Ctrl+F), ни ванилью; конфликт-контекст GUI; категория своя.

### Этап 3 — справочные страницы (4 примера, en + ru, рядом с5 существующими)
| Страница | Пример | Связь |
|---|---|---|
| `mi_machines.md` | технологическая машина MI (`modern_industrialization:electric_furnace`) | frontmatter `item_ids` + правило `machine`/`item` в mappings |
| `ae2_component.md` | компонент AE2 (`ae2:fluix_crystal`) | `item_ids` + namespace-правило `ae2` → storage |
| `fd_cooking.md` | рецепт Farmer's Delight (`farmersdelight:cooked_rice`, `farmersdelight:cooking/cooked_rice`, кастрюля) | `item_ids` + правила `recipe`/`block`/`machine` |
| `vanilla_items.md` | ванильный предмет (`minecraft:crafting_table`) | `item_ids` + namespace `minecraft` → index |

Существующие страницы не удалялись; `native_guides.md` дополнен правдивым упоминанием
новых EMI-ссылок (en+ru). Локализации ru_ru/en_us сохранены и дополнены
(команды/клавиша/сообщения) — паритет проверяется `scripts/build.py` (18 страниц, PASS).

### Этап 4 — сборка и QA
- `compileJava` —0 ошибок; `build` — PASS (`modpack-guide-0.1.0.jar`, ресурсы книги
  включены в jar через `sourceSets.main.resources.srcDir 'resourcepack'`, `expand`
  ограничен только `neoforge.mods.toml`).
- Ресурсная валидация `scripts/build.py` — PASS (18 страниц, JSON, навигация, ссылки,
  `item_ids`, цели mappings, паритет локализаций).

## 2. Серверный smoke (dedicated server, без клиентских классов)

| Прогон | Опции | Результат |
|---|---|---|
| `qa-base` | полный dev-runtime (EMI, GuideME, ponder, FTB) | `STARTED saved=yes`,0 FATAL;4 ошибки `NeoForgeDevDistCleaner/DISTXFORM` — **внешние и существовали до правок** (те же4 в логе 2026-11-10), приходят от классов библиотек |
| `qa-noopt` | `-PnoOptional` — **без всех необязательных модов** (только NeoForge + Modpack Guide) | `STARTED saved=yes errors=0` — отсутствие необязательных модов не крашит |
| `qa-base2` | дефолтный runtime (EMI + GuideME) | `STARTED saved=yes errors=0` |

Логи: `.port-tools/qa-out/audit-2026-11-11/qa-{base,noopt,base2}/` (`summary.txt`,
`errors.txt`, `server.log`).

## 3. Клиентский QA (Xvfb, quickPlay-мир из серверного smoke)

Клиент: GuideME + EMI + наш мод + Modern Industrialization + AE2 + Farmer's Delight
(`-PwithPackMods`), heap ограничен `-Xmx2048m` (первый прогон убит OOM-killer'ом при
параллельном клиенте другого агента; exit137).

### Сценарии навигации (подтверждено логом `Guide navigation:` и скриншотами)
| # | Сценарий | Результат | Доказательство |
|---|---|---|---|
| 1 | `/modpackguide open modern_industrialization:electric_furnace` → страница MI | ✅ `-> mi_machines.md (item-index, PAGE)` | скриншот `04c`, лог client2 |
| 2 | `/modpackguide open minecraft:crafting_table` → ванильная страница | ✅ `-> vanilla_items.md (item-index, PAGE)` + CHAT «Opened guide page» | `12-vanilla-page.png`, лог client3 |
| 3 | `/modpackguide open ae2:fluix_crystal` → страница AE2 | ✅ `-> ae2_component.md (item-index, PAGE)` + CHAT | лог client4, `34`/скриншоты |
| 4 | EMI: индекс → поиск `fluix` → наведение на Fluix Crystal (tooltip AE2) | ✅ контекст EMI доступен, наведение работает | `17/18/19.png` |
| 5 | EMI: открытие вида рецепта кликом по предмету | ✅ рецепт отображается (в т.ч. наш декоратор в этом прогоне зарегистрирован: лог «EMI recipe decorator registered») | `21/22.png` |
| 6 | неизвестный предмет `/modpackguide open notamod:missing_item` | ⚠️ **найден и исправлен баг** (26.x: аргументы translatable обязаны быть String/Component/Number/Boolean — был IllegalArgumentException) — фикс внесён в `GuideActions`/`EmiGuideActions`/`GuideNavigator`; повторная игровая проверка — в финальной сессии | лог client3 (стек), правки в дереве |
| 7 | клавиша H в GUI | ⚠️ до фикса не срабатывала (vanilla ставит `KeyMapping.click` только без экрана); фикс через `ScreenEvent.KeyPressed.Post` внесён и собран — игровая верификация в финальной сессии | см. §5 |

### Инциденты QA (внешние)
- **Гонка X-фокуса**: параллельный клиент другого агента (`EMI-Compendium`, Xvfb :99)
  перехватывал ввод — часть действий попадала не в то окно. Клиент остановлен, финальная
  сессия планируется после завершения соседней.
- Ограничение памяти машины: первый клиент убит OOM (exit137) — лечено `-Xmx2048m`.

## 4. Исправленные по ходу QA дефекты
1. `Component.translatable(id)` с `Identifier` → `IllegalArgumentException`
   (26.x принимает только Component/Number/Boolean/String) — все аргументы приведены к
   строкам + защита в `GuideNavigator.message`.
2. Клавиша H не работала в экранах (vanilla `KeyboardHandler: handlesGameInput =
   screen == null`) — добавлен обработчик `ScreenEvent.KeyPressed.Post` + debounce.
3. OOM клиента — `jvmArgument('-Xmx2048m')` в run-секции.
4. `KeyMapping.Category.register` deprecated — переход на `new Category(...)` +
   `RegisterKeyMappingsEvent.registerCategory`.
5. Runtime-зависимость FTB/pдonr: включённые в runtime FTB Quests + MI дают
   `NoClassDefFoundError: dev.ftb.mods.ftbquests.events.ClearFileCacheEvent`
   (MI-фасад ссылается на старый пакет `events`, в доступных джарах класс в `api.event`) —
   FTB/pdonder-библиотеки переведены в `-PwithAdapterLibs` (вне дефолтного runtime).

## 5. Осталось доверить финальной сессии клиента
- [ ] FD-сценарий: открытие `fd_cooking.md` (4-й обязательный сценарий) + CommandLink → EMI.
- [ ] Обратный переход: клик по `<CommandLink>` на странице → экран рецептов EMI.
- [ ] Клавиша H (фикс собран): наведение в EMI → страница.
- [ ] Неизвестный предмет после фикса: сообщения без ошибки в логе.
- [ ] `/reload` → повторная навигация.
- [ ] Переключение ru_ru ↔ en_us (см. §6 — статически обе локализации сохранены).
- [ ] Итоговые скриншоты EMI → GuideME в `docs/qa/screenshots/`.

## 6. Локализации
- Статус: обе локализации сохранены, паритет ключей и страниц проверяется сборочным
  скриптом (`PASS: 18 localized pages`). Все новые сообщения/клавиша добавлены в en_us и ru_ru.
- Игровое переключение языка — пункт финальной сессии.

## 7. Адаптеры: реализовано / осталось
| Адаптер | Статус |
|---|---|
| Контекстное ядро + реестр соответствий | ✅ реализовано |
| GuideME (навигация, ItemIndex, страницы) | ✅ реализовано |
| EMI (команды, клавиша, кнопка рецепта, обратный переход) | ✅ реализовано |
| Ponder | ⏸ вне объёма задания (заглушка `PonderIntegration` сохранена) |
| FTB Quests | ⏸ вне объёма (адаптер не вызывается; FTB-библиотеки вне runtime по умолчанию) |
| MineColonies / Mekanism / Neo Vitae | ⏳ не начаты (см. `docs/INTEGRATION_PLAN.md`) |

## 8. Итог
- JAR: `build/libs/modpack-guide-0.1.0.jar` (собирается `./gradlew build`).
- Реестр контекстных ссылок работает; из EMI/команд открываются страницы GuideME;
  неизвестный предмет обрабатывается без краша (фикс проверен компиляцией, игровая
  верификация — финальная сессия); серверные smoke зелёные, включая запуск без
  необязательных модов; обе локализации сохранены.
