# Client and multiplayer acceptance

## Automated client smoke

Run `xvfb-run -a ./gradlew --no-daemon runClientGameTest` on Linux with Java 25,
Xvfb and software graphics, or `./gradlew --no-daemon runClientGameTest` on a
desktop with supported graphics. The Fabric Client GameTest opens a real client
and isolated integrated test world from source. It checks that the installed
block and its powered-state update arrive on that client, that the English name
resolves, and captures both states. It then opens the real menu by using the
block, verifies synchronized input/output and recipe preview, clicks the mode
toggle, consumes a small batch under steady power, and captures the controls.
The CI job requires both success markers and all three screenshots. Inspect screenshots for expected appearance: this is not a
pixel-comparison test, a check of Russian in-game rendering, or evidence that
two separately launched clients can join an online dedicated server.

We do not use Fabric's dedicated GameTest helper for the two-client claim:
its [26.4 implementation](https://github.com/FabricMC/fabric-api/blob/26.4/fabric-client-gametest-api-v1/src/client/java/net/fabricmc/fabric/impl/client/gametest/util/DedicatedServerImplUtil.java)
explicitly disables online authentication in the temporary test server. This
project gate requires the dedicated server's normal online authentication.

## Remaining manual gate for issue #1

Use a throwaway world, an online-mode dedicated server, and two independent
officially authenticated clients. Restrict server access with the normal
whitelist. Use the same exact released JAR and platform versions on all three.
Verify the published SHA-256 first. Do not copy credentials into test logs.

1. Record mod tag and JAR SHA-256, Minecraft, Java, Fabric Loader and Fabric API.
   Set one client to English and the other to Russian. Confirm both can join;
   check the item/block, unpowered and powered texture, and normal locales.
2. Build one automatic stonecutter with a feed hopper, an output hopper into a
   chest, and a controllable pulse. Clear input and output inventories. Put
   exactly 12 stone into the feed. Open the screen with an empty hand. Confirm
   the middle preview names the result and indicates slabs per cut, not the
   chest total. Choose the stone slab recipe in Pulse mode, then run one
   pulse with no pickup to verify two slabs per consumed stone. A steady signal
   must not cut again.
3. For each of the next pulses, try to pick up the result with both clients
   while the output hopper is running. Count slabs for both players, the drain
   hopper, chest, and machine output. If `N` stone was consumed, the combined
   count must be exactly `2 × N`. Count raw stone in the feed and machine as
   well; pickups, discarded items, and pre-existing stacks must not skew totals.
4. Fill the output, pulse once, and verify input is unchanged. Free enough
   output capacity, then pulse again and verify exactly one craft. Reconnect
   one client and confirm the recipe, displayed state, and inventories agree.
5. Repeat with Continuous selected and the lower hopper not powered separately.
   Confirm that held power drains the feed through both hoppers. Fill the output
   and confirm no further input is consumed; make room without changing the
   cutter's signal and confirm it resumes. Return to Pulse, then reconnect and
   check that the mode persists. Verify in both English and Russian when possible.
6. Record a table of results, any deviations, and screenshots in issue #1.
   Report the two real clients separately from simulated-player GameTests.
