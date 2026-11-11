# Интеграционный план адаптеров (Modpack Guide Integration)

## 1. EMI Adapter (emi)
- **Цель:** Регистрация рецептов из гайдов в EMI, быстрый переход к гайдам из рецептов.
- **API:** dev.emi.emi.api.EmiRegistry (addCategory, addRecipe, addWorkstation).
- **Данные:** Чтение JSON из docs/ (аудит: 5 тем, 10 страниц) + Registry.
- **Риск:** Синхронизация жизненного цикла (plugin register).

## 2. GuideME Adapter (guideme)
- **Цель:** База для справочника.
- **API:** guideme.GuidesCommon (openGuide, navigateTo).
- **Данные:** data-driven JSONs (guideme_guides/).
- **Риск:** Отсутствие явного API-пакета в jar (все в guideme.*).

## 3. Ponder Adapter (ponder)
- **Цель:** Интеграция Ponder-сцен в GuideME.
- **API:** com.simibubi.create.foundation.ponder.PonderRegistry.
- **Данные:** Регистрация сцен по ComponentID (аудит: сцены по ID).
- **Риск:** Необходимость Create-зависимости (несинк, только API).

## 4. FTB Quests Adapter (ftbquests)
- **Цель:** Привязка квестов к гайдам.
- **API:** dev.ftb.mods.ftbquests.api.FTBQuestsAPI.
- **Данные:** Квестовые файлы прогрессии.
- **Риск:** Запрет автозавершения (только просмотр).
