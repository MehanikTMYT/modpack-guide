# Modpack Guide Integration

Первый артефакт — ресурсный пакет GuideME с пятью страницами на английском и русском. Собственная книга `modpack_guide:book`, навигация и перекрёстные ссылки; поиск, история и fallback предоставляет GuideME.

Сборка/статическая проверка: `python3 scripts/build.py` (Python 3 и PyYAML). ZIP появится в `build/`. Поместите ZIP в клиентскую папку resourcepacks, включите его при установленном GuideME для Minecraft 26.1.2. Для тестовой выдачи книги используйте `/give @s guideme:guide[guideme:guide_id="modpack_guide:book"]` с необходимыми правами. Команда следует документации проверенного GuideME 26.1.14-beta.

Это resource pack, не Java-мод и не datapack. Он не добавляет рецептов, ограничений progression и игровых предметов помимо конфигурации стандартной книги GuideME. Не устанавливать ZIP в mods.

Проверка статической структуры не заменяет запуск клиента. Клиентское открытие книги, поиск, кириллица и reload ещё не проверены. Адаптеры Ponder/EMI/quests, context API и реальные данные машин ещё не реализованы. [Аудит](docs/AUDIT.md).
