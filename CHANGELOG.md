# Changelog

## 0.2.0-alpha.1

- Open a new machine screen with input and output slots, a localized recipe preview and yield per cut, and a mode button.
- Pulse remains the default in existing worlds. Continuous mode cuts at most once per eight game ticks while powered; it pauses if the output is full and resumes when the inventory changes.
- Vanilla powered hoppers still lock. Power the cutter separately and place an unpowered downward-facing hopper beneath it.
- This is a new Fabric 26.4 alpha for acceptance testing, not a stable release.

### По-русски

- Добавлен экран с входом, выходом, названием и выходом рецепта за один рез, стрелками выбора и кнопкой смены режима.
- В старых мирах сохранён режим «рез на импульс». В непрерывном режиме камнерез работает при питании не чаще одного реза за восемь тиков; заполненный выход приостанавливает обработку.
- Запитанная воронка по-прежнему блокируется по правилам Minecraft. Подавайте питание на камнерез отдельно, а под ним ставьте незапитанную воронку, направленную вниз.
- Новая альфа для Fabric 26.4, не стабильный релиз.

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
