# Changelog

## 0.1.0-alpha.2

- Fix item loss when recovering input or taking output into a full or partly full Creative inventory. The cutter now removes only the items actually received; any remainder stays in its slot.
- Survival recovery, recipes, redstone, automation and save format are unchanged. This is a Fabric 26.4 alpha, not a stable release.

### По-русски

- Исправлена потеря предметов при возврате сырья или получении результата в заполненный или почти заполненный инвентарь игрока в творческом режиме. Камнерез отдаёт только то, что поместилось; остаток остаётся в слоте.
- Режим выживания, рецепты, редстоун, автоматизация и формат сохранения не изменились. Это альфа для Fabric 26.4, не стабильный релиз.

## 0.1.0-alpha.1
- Add an automatic stonecutter with hopper input and output and one cut per redstone pulse.
- Configure a vanilla stonecutting recipe in-world, without consuming the optional output sample.
- Persist recipe and inventory, with English and Russian player text.
