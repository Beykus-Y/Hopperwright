# Hopperwright

Hopperwright adds one small vanilla-style automation block to Minecraft Java: the Automatic Stonecutter. It runs any available stonecutting recipe on redstone pulses without replacing the vanilla station or requiring a power API.

## Install

1. Install Fabric Loader 0.20.1 or later for **Minecraft Java 26.4** and use Java 25.
2. Put Fabric API for 26.4 and the Hopperwright release JAR in the game's `mods` directory. Install the same mod on the dedicated server and all players' clients.
3. For multiplayer, back up your world before introducing or upgrading any mod.

## Use

Craft a machine with a stonecutter in the center, one hopper on each side and one iron ingot above and below. Add the material by right-clicking the top face, or by a hopper from above or a horizontal face. Use a sorted input feed: an incompatible stack can block the single input slot without consuming anything. A hopper **below** can take only completed output.

- With an empty hand, sneak-right-click to cycle the recipes valid for the loaded input; the action bar names the output.
- Alternatively, right-click a side face with an example output item to select the first matching recipe by ID. The sample is not consumed.
- Give the machine a redstone pulse: one cut on each rising edge, not continuously while powered. Empty inputs, a removed recipe or a blocked output do nothing; a new rising edge is required after refilling/unblocking. Signals that change while the chunk is unloaded are not processed.
- Empty-hand right-click takes output up to available player inventory space and displays status. Sneak-right-click the underside with empty hands to recover the input, or break the machine. The machine grants no XP.

**If slabs stay in the machine:** In a vertical setup, place a downward-facing output hopper directly below the cutter and a chest directly below that hopper. For a known-good signal layout, place a redstone block directly beside the **cutter at the same height**, not beside either hopper. Remove and replace it for a new pulse. Like any vanilla hopper, a powered lower hopper stops transferring. Remove power from the lower hopper and existing output can drain without a new cut; the cutter may remain powered. Check that the chest has space.

**Current scope:** Fabric 26.4 only. Vanilla stations are unchanged. The loom, grindstone, NeoForge and old Minecraft versions are not yet supported. Modpack-specific compatibility depends on its datapacks and mods.

## По-русски

Hopperwright добавляет автоматический камнерез. Положите камнерез в центр верстака, поставьте по воронке слева и справа и по железному слитку сверху и снизу. Загрузите материал правым кликом по верхней стороне или воронкой сверху или сбоку. Воронка под блоком забирает только результат. Присядьте и нажмите ПКМ пустой рукой, чтобы перебрать рецепты, либо нажмите ПКМ по боковой грани с образцом результата в руке. Образец не расходуется. Один импульс редстоуна выполняет одну операцию; переполненный выход не расходует вход. Для сервера и клиентов нужны Fabric 26.4, Fabric API и мод. Опыт не начисляется.

**Если плиты остаются в камнерезе:** Поставьте воронку прямо под камнерезом, выходом вниз в сундук. Для контрольного импульса поставьте блок редстоуна **сбоку от камнереза на его высоте**, не рядом с воронками. Уберите и поставьте его снова для нового импульса. Запитанная нижняя воронка, как и любая ванильная, не переносит предметы. Снимите питание только с неё: уже готовые плиты уйдут в сундук без нового реза, даже если камнерез остаётся запитан. Проверьте, что в сундуке есть место.

## Build and verify

Use Java 25: `./gradlew --no-daemon build`. The build runs unit tests and dedicated server-side GameTests; test code is not part of the release JAR. Verify the SHA-256 published with a release before installing it.

Original textures and code are MIT-licensed. Hopperwright is not affiliated with Mojang or Microsoft.
