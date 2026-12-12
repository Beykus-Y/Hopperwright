# Hopperwright

Hopperwright adds one small vanilla-style automation block to Minecraft Java: the Automatic Stonecutter. It runs any available stonecutting recipe on a pulse or under sustained power without replacing the vanilla station or requiring a power API.

## Install

1. Install Fabric Loader 0.20.1 or later for **Minecraft Java 26.4** and use Java 25.
2. Put Fabric API for 26.4 and the Hopperwright release JAR in the game's `mods` directory. Install the same mod on the dedicated server and all players' clients.
3. For multiplayer, back up your world before introducing or upgrading any mod.

## Use

Craft a machine with a stonecutter in the center, one hopper on each side and one iron ingot above and below. Add the material by right-clicking the top face, or by a hopper from above or a horizontal face. Use a sorted input feed: an incompatible stack can block the single input slot without consuming anything. A hopper **below** can take only completed output.

- Right-click with an empty hand to open the control panel. Put items in **Input**, take items from **Output**, and use the arrows around **Recipe** to choose a valid recipe. The middle item is only a preview, not a third inventory slot. Its number is the output per cut. **Output** shows only what remains inside the machine, not items already collected by the hopper or chest.
- **Pulse** is the default, including old worlds. One cut happens per rising edge; if input or output blocked it, a fresh edge is required. **Continuous** performs a cut every eight game ticks at most while powered, and resumes on inventory changes when room and valid inputs are available. No cut while unpowered or unloaded, and no catch-up on return. After changing a datapack, reselect the recipe if a stalled powered machine does not resume.
- Sneak-right-click with an empty hand to cycle or, on the underside, recover the input. Right-click a side with an example output to select a matching recipe without using the sample. The machine grants no XP.

**If slabs stay in the machine:** In a vertical setup, place a downward-facing output hopper directly below the cutter and a chest directly below that hopper. For a known-good signal layout, place a redstone block directly beside the **cutter at the same height**, not beside either hopper. In Pulse mode, remove and replace it for a fresh edge. Like any vanilla hopper, a powered lower hopper stops transferring. Remove power from the lower hopper and existing output can drain without a new cut; the cutter may remain powered. Check that the chest has space.

**Current scope:** Fabric 26.4 only. Vanilla stations are unchanged. The loom, grindstone, NeoForge and old Minecraft versions are not yet supported. Modpack-specific compatibility depends on its datapacks and mods.

## По-русски

Hopperwright добавляет автоматический камнерез. Положите камнерез в центр верстака, поставьте по воронке слева и справа и по железному слитку сверху и снизу. Загрузите материал правым кликом по верхней стороне или воронкой сверху или сбоку. Воронка под блоком забирает только результат. Нажмите ПКМ пустой рукой, чтобы открыть экран. Вход слева, готовые предметы справа, стрелки вокруг предпросмотра выбирают рецепт. Под ним показано, сколько предметов получится за один рез. Число справа учитывает только предметы внутри камнереза, без тех, что ушли в воронку или сундук. По умолчанию режим «рез на импульс». Кнопка переключает на постоянную работу при питании (не чаще одного реза за 8 игровых тиков). Переполненный выход не расходует вход; в непрерывном режиме обработка возобновится после освобождения места. Не подавайте сигнал на нижнюю воронку: ванильный редстоун блокирует её. Для сервера и клиентов нужны Fabric 26.4, Fabric API и мод. Опыт не начисляется.

**Если плиты остаются в камнерезе:** Поставьте воронку прямо под камнерезом, выходом вниз в сундук. Для контрольного импульса поставьте блок редстоуна **сбоку от камнереза на его высоте**, не рядом с воронками. В режиме импульсов уберите и поставьте блок снова для нового реза. Запитанная нижняя воронка, как и любая ванильная, не переносит предметы. Снимите питание только с неё: уже готовые плиты уйдут в сундук без нового реза, даже если камнерез остаётся запитан. Проверьте, что в сундуке есть место.

## Build and verify

Use Java 25: `./gradlew --no-daemon build`. The build runs unit tests and dedicated server-side GameTests; test code is not part of the release JAR. Verify the SHA-256 published with a release before installing it.

Original textures and code are MIT-licensed. Hopperwright is not affiliated with Mojang or Microsoft.
