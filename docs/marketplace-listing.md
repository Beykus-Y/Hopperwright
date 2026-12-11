# Hopperwright marketplace listing

Copy the listing sections below as appropriate. These describe the GitHub prerelease [v0.1.0-alpha.1](https://github.com/Beykus-Y/Hopperwright/releases/tag/v0.1.0-alpha.1), not later development builds. No marketplace submission has been made.

## Fields

- **Name:** Hopperwright
- **Suggested slug:** `hopperwright`
- **English summary:** A redstone-powered stonecutter that remembers its recipe and works with hoppers.
- **Русское краткое описание:** Автоматический камнерез: запоминает рецепт, режет по импульсу редстоуна и работает с воронками.
- **Release channel:** Alpha
- **File:** `hopperwright-0.1.0-alpha.1.jar`
- **Game / loader:** Minecraft Java Edition 26.4 / Fabric
- **License:** MIT
- **Suggested categories:** Game Mechanics / Technology on Modrinth; Automation / Redstone on CurseForge, if available.
- **Search phrases:** automatic stonecutter, hopper automation, redstone pulse, Fabric, автоматический камнерез, воронки, редстоун.

## English description

Feed stone into a hopper and cut it into stairs, slabs, or walls with redstone. Hopperwright adds one automatic stonecutter without changing vanilla workstations.

1. Load a matching material through the top or a side hopper. Use a sorted feed: an incompatible stack can block the single input slot.
2. Sneak-right-click with an empty hand to cycle valid recipes, or right-click a side with an example output item to select its recipe. The sample is not consumed.
3. Send a redstone pulse. Each rising edge triggers one operation; holding the signal does not keep it cutting. A hopper below takes only finished output. If the output is full, the machine keeps the input intact and needs a fresh pulse after you clear it.

**Install:** Use Minecraft Java Edition 26.4, Java 25, Fabric Loader 0.20.1 or later, and Fabric API for 26.4. Put the mod and Fabric API JARs in the `mods` folder. For multiplayer, install matching builds on the dedicated server and all joining clients. Back up your world before trying the alpha.

**Scope and testing:** The alpha includes only the automatic stonecutter and gives no XP. It does not add a loom or grindstone. Minecraft 1.21.1 and NeoForge are not supported or tested for this release. The released build passed 5 unit tests, 10 server GameTests for the mod, and a packaged dedicated-server startup check. We have not verified a session with two real clients or server cost at scale. The original release CI did not include physical chunk unload and reload; separate acceptance is tracked in [#2](https://github.com/Beykus-Y/Hopperwright/issues/2). Redstone changes while the machine's chunk is unloaded are not processed.

**Feedback:** Try adding materials, sending a pulse, blocking output, and reopening a test world. If anything behaves unexpectedly, include the game, loader, and mod versions, your hopper layout, and what you expected versus what happened in [GitHub Issues](https://github.com/Beykus-Y/Hopperwright/issues). Remove private information from logs you share.

**Development disclosure:** AI agents produced the initial implementation and project documentation. [Source code](https://github.com/Beykus-Y/Hopperwright) and [release checks](https://github.com/Beykus-Y/Hopperwright/actions/runs/48887084273) are public.

## Русское описание

Загрузи камень через воронку и режь его на ступеньки, плиты или стены по сигналу редстоуна. Hopperwright добавляет один автоматический камнерез и не меняет ванильные рабочие станции.

1. Подавай подходящий материал воронкой сверху или сбоку. Лучше использовать сортировку: неподходящая стопка может занять единственный входной слот.
2. Присядь и нажми ПКМ пустой рукой, чтобы перебрать доступные рецепты. Или нажми ПКМ по боковой грани с образцом результата в руке. Образец не расходуется.
3. Подай импульс редстоуна. Камнерез выполняет одну операцию на нарастающем фронте; постоянный сигнал его не запускает повторно. Воронка снизу забирает только готовый результат. Если выход заполнен, сырьё не расходуется. После освобождения выхода нужен новый импульс.

**Установка:** Minecraft Java Edition 26.4, Java 25, Fabric Loader 0.20.1 или новее и Fabric API для 26.4. Положи JAR мода и Fabric API в папку `mods`. Для мультиплеера поставь одинаковые сборки на выделенный сервер и клиент каждого игрока. Перед проверкой альфы сделай резервную копию мира.

**Что проверено:** В альфе есть только автоматический камнерез. Ткацкого станка и точила нет, опыт не начисляется. Minecraft 1.21.1 и NeoForge не заявлены и не проверялись. Сборка прошла 5 модульных тестов, 10 серверных GameTest мода и проверку запуска выделенного сервера с релизным JAR. Сессию с двумя реальными клиентами и нагрузку при большом числе станций ещё не проверяли. Первоначальный CI релиза ещё не включал реальную выгрузку и загрузку чанка; отдельная приёмка отслеживается в [#2](https://github.com/Beykus-Y/Hopperwright/issues/2). Изменения сигнала в выгруженном чанке не обрабатываются.

**Обратная связь:** В тестовом мире подай сырьё и импульс, заполни выход и затем перезайди в мир. Если что-то пошло не так, укажи в [GitHub Issues](https://github.com/Beykus-Y/Hopperwright/issues) версии игры, загрузчика и мода, расположение воронок, ожидаемый и фактический результат. Удали личные данные из приложенных логов.

**Об участии ИИ:** ИИ-агенты написали первоначальную реализацию и документацию проекта. [Исходники](https://github.com/Beykus-Y/Hopperwright) и [проверки релиза](https://github.com/Beykus-Y/Hopperwright/actions/runs/48887084273) открыты.

## Changelog for the alpha file

- EN: First alpha. Adds the automatic stonecutter, remembered recipes, one cut per redstone pulse, and sided hopper access. A full output stops processing without consuming input. No other workstations.
- RU: Первая альфа. Добавлен автоматический камнерез с выбором рецепта, обработкой по импульсу редстоуна и воронками. При заполненном выходе сырьё не расходуется. Других станций нет.

## Maintainer checklist (not listing copy)

- [x] GitHub prerelease is the download source. Candidate commit: [`f1b21d26`](https://github.com/Beykus-Y/Hopperwright/commit/f1b21d26ee250cdbfabd88a510657e9613214db7). [Exact build](https://github.com/Beykus-Y/Hopperwright/actions/runs/48887084273) succeeded. The release includes the runtime JAR and `SHA256SUMS.txt`; GitHub reports JAR SHA-256 `f8fccded961192cfceeea28d695373ad8717b2a6d5126510802454c0b003f761`.
- [ ] **CurseForge: not submitted; account authorization is unknown.** When authorized, put English before Russian, use native file upload (no external download links in the listing), tag only Fabric / 26.4, select Alpha, and provide an original 400 × 400 PNG. Use real screenshots if available. Alpha-only projects may be limited to website discovery. [Moderation rules](https://support.curseforge.com/support/solutions/articles/9000197279-moderation-policies) · [File types](https://support.curseforge.com/support/solutions/articles/9000197242-file-types-and-additional-fields).
- [ ] **Modrinth: not submitted; ineligible for public listing in the current agent-led form if almost entirely AI-generated with minimal genuine human contribution.** Human prompting or testing alone does not qualify. Only revisit public submission if meaningful human-authored contributions change that assessment. Disclose AI-generated code and text accurately, and do not upload primarily or fully AI-generated icons or showcase images. Disclosure does not override eligibility. [AI policy](https://support.modrinth.com/en/articles/16551575-disclosure-and-usage-of-ai) · [Content disclosures](https://support.modrinth.com/en/articles/16567675-content-disclosures).
- [ ] Update compatibility and test claims only against the exact artifact being listed. Do not copy future client, chunk, or performance results onto this existing alpha release.

## Market rationale

[Autocrafters](https://modrinth.com/mod/autocrafters) already implements stonecutting, grinding, and weaving automation, with roughly 4.8K Modrinth downloads at research time and Fabric support through 1.21.4. [AutoCutter](https://www.curseforge.com/minecraft/mc-mods/autocutter) already implements the stonecutter loop on Forge/NeoForge 1.21.1. [Bulk Stonecutting](https://modrinth.com/mod/bulk-stonecutting) serves a different need as a client inventory helper. Hopperwright's niche is a small standalone Fabric 26.4 block with safe output backpressure, not a new mechanic or a guarantee of adoption.
