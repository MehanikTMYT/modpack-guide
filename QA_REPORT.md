# QA_REPORT — Modpack Guide Integration (GuideME + EMI)

Дата: 2026-11-11 → 2026-11-12 · Ветка: `integration` · Дерево: `/root/home/forks/modpack-guide`
Платформа: Minecraft 26.1.2, NeoForge 26.1.2.126, Java 25
Итоговый JAR: `build/libs/modpack-guide-0.1.0.jar`
Логи: `.port-tools/qa-out/audit-2026-11-11/qa-{base,noopt,base2}/` (сервер),
`.port-tools/qa-out/audit-2026-11-11/qa-client/client{2..9}.log` (клиент),
скриншоты: `docs/qa/screenshots/` (87 шт.).

## 1. Что реализовано

### Этап 1 — контекстное ядро (common)
| Компонент | Файл | Назначение |
|---|---|---|
| `GuideContext` | `src/.../context/GuideContext.java` | измерения: предмет / блок / рецепт / тип машины / namespace |
| `GuideLookup` | `context/GuideLookup.java` | результат `PAGE`/`SECTION`/`NONE` + источник (`item-index`, `rule:N`, `default-section`, `page-missing-fallback`) |
| `ContextRule` | `context/ContextRule.java` | правило: условия AND, маска `*`, цель `page`\|`section` |
| `ContextRegistry` | `context/ContextRegistry.java` | чтение `assets/modpack_guide/guide_context/mappings.json` с classpath (работает и на клиенте, и на сервере), первое совпавшее правило побеждает |
| `GuideNavigator` | `guideme/GuideNavigator.java` | полный конвейер: ItemIndex (`item_ids`) → правила → `default_section` → NONE; открытие страницы; guard `ModList.isLoaded("guideme")` + dist-guard |

Формат соответствий: **`docs/CONTEXT_MAPPING_FORMAT.md`**. Новая запись — только JSON
(Java не меняется); `scripts/build.py` статически проверяет существование цели каждого
правила в книге, валидность `item_ids`, паритет локализаций.

Разделение client/common: контекстное ядро — common; клиентские обработчики
(`client/*`, `emi/*`) — `@EventBusSubscriber(modid, value = Dist.CLIENT)`; на dedicated
server классы не загружаются (подтверждено smoke).

### Этап 2 — интеграция EMI (только публичные API, без миксинов и правок EMI/GuideME)
1. **Команда `/modpackguide open <id>`** (NeoForge client command) — предмет/блок →
   страница; неизвестный id → сообщение + fallback на раздел (без краша).
2. **Команда `/modpackguide recipes <id>`** — экран рецептов EMI
   (`EmiApi.getRecipeManager().getRecipesByOutput` + `EmiApi.displayRecipes`); её же
   используют ссылки `<CommandLink>` на страницах книги.
3. **Команда `/modpackguide page <path>`** — прямое открытие страницы.
4. **Клавиша H** (категория «Modpack Guide», `KeyConflictContext.GUI`, переназначаемая):
   предмет/рецепт под курсором в EMI → страница. Ловушка vanilla 26: `KeyMapping.click()`
   ставится только при закрытом экране (`KeyboardHandler: handlesGameInput = screen == null`),
   поэтому в GUI навигация реализована через `ScreenEvent.KeyPressed.Post` (срабатывает,
   только когда экран не поглотил клавишу — ввод в поиске EMI/чате не перехватывается)
   + debounce 400 мс от key-repeat. Конфликты исключены: GuideME=G, EMI=R/U/A/Backspace/
   Shift/Ctrl+O/Ctrl+F, ванильных назначений на H нет.
5. **Кнопка «Открыть руководство» на отображении рецепта EMI** — `EmiRegistry.addRecipeDecorator`
   (поддерживаемая точка расширения; гейт `EmiConfig.showRecipeDecorators` — включён по
   умолчанию в dev-среде, в проде включается опцией `dev.show-recipe-decorators`).
   Кнопка появляется только при реально существующей странице.
6. **Обратный переход страница → EMI**: `<CommandLink command="/modpackguide recipes …">` →
   `ClientPacketListener.sendCommand` → локальный клиентский диспетчер NeoForge →
   `EmiApi.displayRecipes`. Без серверной части, без payload, без миксинов.

### Этап 3 — справочные страницы (4 примера, en + ru, рядом с5 существующими)
| Страница | Пример | Связь |
|---|---|---|
| `mi_machines.md` | машина MI (`modern_industrialization:electric_furnace`) | `item_ids` + правила `machine`/`item` |
| `ae2_component.md` | компонент AE2 (`ae2:fluix_crystal`) | `item_ids` + namespace `ae2` |
| `fd_cooking.md` | рецепт FD (`farmersdelight:cooked_rice`, `farmersdelight:cooking/cooked_rice`) | `item_ids` + правила `recipe`/`block`/`machine` |
| `vanilla_items.md` | ванильный предмет (`minecraft:crafting_table`) | `item_ids` + namespace `minecraft` |

Существующие страницы не удалялись; `native_guides.md` дополнен правдивым упоминанием
EMI-связей (en+ru). Локализации ru_ru/en_us сохранены и дополнены (команды/клавиша/
сообщения); `scripts/build.py`: **PASS: 18 localized pages** (паритет ключей и страниц).

## 2. Серверный smoke (dedicated server, без клиентских классов)

| Прогон | Опции | Результат |
|---|---|---|
| `qa-base` | полный dev-runtime | `STARTED saved=yes`, 0 FATAL;4 ошибки `NeoForgeDevDistCleaner/DISTXFORM` — **внешние, существовали до правок** (идентичны логу 2026-11-10), исходят от классов библиотек |
| `qa-noopt` | `-PnoOptional` — **без всех необязательных модов** (только NeoForge + Modpack Guide) | `STARTED saved=yes errors=0` — отсутствие необязательных модов не крашит |
| `qa-base2` | дефолт (EMI + GuideME) | `STARTED saved=yes errors=0` |

## 3. Клиентский QA (Xvfb, quickPlay-мир, `-PwithPackMods`: GuideME+EMI+MI+AE2+FD)

### Сценарии навигации — 4 обязательных + добровольные, все подтверждены логом `Guide navigation:` и скриншотами
| # | Сценарий | Результат | Доказательство |
|---|---|---|---|
| 1 | `/modpackguide open modern_industrialization:electric_furnace` | ✅ `-> mi_machines.md (item-index, PAGE)` | `04c`, `96-ru-page.png` (RU) |
| 2 | `/modpackguide open minecraft:crafting_table` | ✅ `-> vanilla_items.md (item-index, PAGE)` + CHAT | `12-vanilla-page.png` |
| 3 | `/modpackguide open ae2:fluix_crystal` | ✅ `-> ae2_component.md (item-index, PAGE)` + CHAT (EN и RU) | `100-ru-ae2-after-reload.png` |
| 4 | `/modpackguide open farmersdelight:cooked_rice` | ✅ `-> fd_cooking.md (item-index, PAGE)` + CHAT | `51-fd-page.png` (EN), `101-en-final.png` |
| 5 | неизвестный предмет `notamod:missing_item` | ✅ CHAT «Unknown item…» + «No exact page → index.md»; лог `-> index.md (default-section, SECTION)`; **без исключения в логе** | логи client5 |
| 6 | клавиша H над предметом EMI (инвентарь, индекс) | ✅ `minecraft:oak_log -> index.md (rule:8, SECTION)` + CHAT (namespace-правило через хоткей); плюс graceful «Point at an item…» при пустом курсоре | `63-keybind2.png` |
| 7 | EMI: поиск `fluix` → наведение на Fluix Crystal → вид рецепта | ✅ tooltip AE2, рецепт открывается | `17/18/19/21/22.png` |
| 8 | **кнопка декоратора на рецепте EMI**: лог → тултип → клик | ✅ `EMI decorator: button added … -> ae2_component.md at (-17,0)`; тултип «Open guide (ae2_component…»; клик → `Opened guide page: ae2_component.md` | `84/87/88.png` |
| 9 | **обратный переход**: клик `<CommandLink>` на странице FD | ✅ команда выполнена из страницы (лог `/modpackguide recipes …`) и `/modpackguide recipes ae2:fluix_crystal` → CHAT «Showing EMI recipes…» + экран рецептов EMI открыт | `52/53.png` |
| 10 | **`/reload`** | ✅ CHAT «Перезагрузка!» (после включения прав через «Открыть мир для сети»); EMI выполнил полный re-sync (`Recipes synchronized, reloading EMI`) | логи client8/client9 |
| 11 | **навигация ПОСЛЕ `/reload`** | ✅ `-> ae2_component.md (item-index, PAGE)` + CHAT | лог client9 |
| 12 | **языки**: en (весь день) → **ru** (`lang:ru_ru`: тост «Ходите — И, А, С и Д», страница «Машины Modern Industrialization», CHAT «Открыта страница руководства…», экран смерти «Вы умерли!») → **en в игре** (Options → Language → English, CHAT «Opened guide page…») | ✅ пара ru↔en переключена в обе стороны | `96-ru-page.png`, `100-ru-ae2-after-reload.png`, `101-en-final.png` |
| 13 | F3+T (перезагрузка ресурсов клиента) | ✅ навигация и кнопка работают после | лог client6 |
| 14 | отсутствие необязательных модов | ✅ серверный smoke `qa-noopt errors=0`; все вызовы GuideME/EMI закрыты guard'ами | §2 |

## 4. Найденные и исправленные по ходу QA дефекты
1. **`Component.translatable` c `Identifier`** → `IllegalArgumentException: TranslatableContents'
   arguments must be either a Component, Number, Boolean, or a String` (26.x) — все аргументы
   приведены к строкам, плюс защита в `GuideNavigator.message`. Повторно проверено в игре ✓.
2. **Клавиша H не работала в экранах** (vanilla `KeyMapping.click` только без экрана) —
   добавлен `ScreenEvent.KeyPressed.Post` + debounce; проверено в игре ✓.
3. **Кнопка декоратора не рисовалась**: EMI `EmiDrawContext.drawTexture` жёстко шлёт
   `textureWidth/Height=256` (как у своего `buttons.png`) — при нашей текстуре 12×36 UV
   указывал на долю пикселя. Фикс: текстура `guide_button.png` сделана 256×256
   (контент0..12×0..36), после F3+T кнопка отрисовалась (синие пиксели найдены) и кликнулcя ✓.
4. **OOM клиента** (exit137 при параллельном клиенте) — `jvmArgument('-Xmx2048m')`.
5. **`KeyMapping.Category.register` deprecated** — `new Category(...)` +
   `RegisterKeyMappingsEvent.registerCategory`.
6. **FTB Quests в runtime ломал MI** (`NoClassDefFoundError:
   dev.ftb.mods.ftbquests.events.ClearFileCacheEvent` — MI-фасад ссылает старый пакет
   `events`, в доступных джарах класс в `api.event`) — FTB/pдonder-библиотеки переведены в
   `-PwithAdapterLibs`, вне дефолтного runtime.

## 5. Ограничения и замечания окружения (не являются дефектами мода)
- **Права клиента**: при join через quickPlay у `LocalPlayer.permissions` оставались
  `NO_PERMISSIONS` → vanilla-команды уровня 2 (`/reload`, `/give`) не парсились клиентом
  («Неизвестная или неполная команда … reload»). Корень цепочки: клиентский парс использует
  `player.permissions()` (`ClientPacketListener:442`), права выставляются entity-событием
 24–28 при join. Лечение в игре: «Открыть мир для сети» с «Использование команд: ВКЛ» —
  `IntegratedServer.publishServer` вызывает `setPermissions` напрямую, после чего `/reload`
  и прочие команды работают. К нашим client-командам (`modpackguide`) отношения не имеет.
- Параллельный клиент другого агента на том же Xvfb гонялся за X-фокус — часть ввода
  перехватывалась; решалось focus-guard'ом и retry-циклами с проверкой лога.
- Два раза игрок погибал от мобов посреди попыток (сами сценарии при этом не затронуты);
  для чистоты последовательности выставлялась сложность peaceful.
- Растровый просмотр скриншотов в сессии может отдавать устаревший кадр (ловушка AGENTS №55) —
  состояние проверялось пиксельным анализом (PIL) и повторными кадрами.

## 6. Сборка
- `compileJava` — 0 ошибок; `build` — PASS; JAR `build/libs/modpack-guide-0.1.0.jar`
  (книга и локализации входят в jar через `sourceSets.main.resources.srcDir 'resourcepack'`;
  `expand` ограничен только `neoforge.mods.toml` — ловушка Groovy-expand №5).
- `python3 scripts/build.py` — PASS (18 страниц, JSON, навигация, ссылки, item_ids, цели
  mappings, паритет en/ru).
- Git: рабочая ветка `integration`, изменения закоммичены (`Implement context registry,
  EMI navigation and four example guide pages`), служебные каталоги в `.gitignore`.

## 7. Адаптеры: реализовано / осталось
| Адаптер | Статус |
|---|---|
| Контекстное ядро + data-driven реестр соответствий | ✅ реализовано |
| GuideME (навигация, ItemIndex, страницы, CommandLink) | ✅ реализовано |
| EMI (команды, клавиша, кнопка рецепта, обратный переход) | ✅ реализовано |
| Ponder | ⏸ вне объёма задания (заглушка сохранена) |
| FTB Quests | ⏸ вне объёма (вызывается из кода нигде; FTB-библиотеки вне runtime по умолчанию) |
| MineColonies / Mekanism / Neo Vitae и др. | ⏳ не начаты (`docs/INTEGRATION_PLAN.md`) |

## 8. Итог (критерии готовности)
| Критерий | Статус |
|---|---|
| Работает реестр контекстных ссылок | ✅ |
| Из EMI можно открыть страницу GuideME | ✅ (команда, клавиша H, кнопка на рецепте) |
| Неизвестный предмет без краша | ✅ (сообщения + fallback на раздел) |
| ≥4 проверенных сценария навигации | ✅ (MI, AE2, FD, ванильный + fallback oak_log) |
| Клиентский и серверный smoke | ✅ (3 серверных прогона, включая без опциональных) |
| Обе локализации сохранены | ✅ (en↔ru переключены в игре, паритет проверяется скриптом) |
| compileJava и build проходят | ✅ |
| Нет ошибок client-only классов на dedicated server | ✅ (`errors=0` в базовом прогоне; DISTXFORM — внешние и существовали ранее) |
| `/reload` + повторная навигация | ✅ |
