---
navigation:
  title: Ванильные предметы (пример)
  parent: index.md
  position: 8
item_ids:
  - minecraft:crafting_table
---

# Ванильные предметы

Это примерная страница книги о ванильном объекте. Верстак — `minecraft:crafting_table`; большинство ванильных предметов через namespace-ссылку попадает на начало этой книги.

- Ванильные рецепты показываются в EMI как любые другие: нажмите клавишу руководства на предмете или выполните `/modpackguide recipes <id>`.
- Для предметов модов клавиша руководства открывает подходящую страницу, если она есть, иначе предлагает раздел книги.
- Если страницы для объекта ещё нет, книга сообщает об этом, а не угадывает: добавьте страницу с frontmatter `item_ids` или правило в `guide_context/mappings.json`.

<CommandLink command="/modpackguide recipes minecraft:crafting_table">Открыть рецепты верстака в EMI</CommandLink>

[На главную](index.md).
