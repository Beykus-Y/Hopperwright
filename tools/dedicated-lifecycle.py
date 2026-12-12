"""Black-box packaged server acceptance for physical chunk lifecycle and saved-world restart."""
import argparse
import hashlib
import json
from math import ceil
from pathlib import Path
import queue
import re
import shutil
import subprocess
import tempfile
import threading
import time

POS = "16384 100 16384"
SIGNAL = "16385 100 16384"
RECIPE = "minecraft:stone_slab_from_stone_stonecutting"
BLOCK = "hopperwright:automatic_stonecutter"
URL = "https://meta.fabricmc.net/v2/versions/loader/26.4/0.20.1/1.1.2/server/jar"

ALPHA_ONE = "hopperwright-0.1.0-alpha.1.jar"
ALPHA_ONE_URL = "https://github.com/Beykus-Y/Hopperwright/releases/download/v0.1.0-alpha.1/" + ALPHA_ONE
ALPHA_ONE_SHA256 = "f8fccded961192cfceeea28d695373ad8717b2a6d5126510802454c0b003f761"
UPGRADE_WORLD = "alpha1-upgrade"


class Server:
    def __init__(self, process, log):
        self.process, self.log = process, log
        self.lines = queue.Queue()
        self.thread = threading.Thread(target=self.relay, daemon=True)
        self.thread.start()

    def relay(self):
        for line in self.process.stdout:
            self.log.write(line)
            self.log.flush()
            self.lines.put(line)
        self.lines.put(None)

    def send(self, command):
        self.log.write(f">>> {command}\n")
        self.log.flush()
        self.process.stdin.write(command + "\n")
        self.process.stdin.flush()

    def wait(self, pattern, seconds=15):
        end = time.monotonic() + seconds
        recent = []
        while time.monotonic() < end:
            try:
                line = self.lines.get(timeout=max(0.01, end - time.monotonic()))
            except queue.Empty:
                break
            if line is None:
                break
            if re.search(pattern, line):
                return line.strip()
            recent.append(line.strip())
        raise RuntimeError(f"server output missing {pattern}; tail: {recent[-8:]}")

    def command(self, command, pattern, seconds=15):
        self.send(command)
        return self.wait(pattern, seconds)

    def wait_loaded(self):
        for attempt in range(40):
            marker = f"HOPPERWRIGHT_LOADED_{attempt}"
            self.send(f"execute if loaded {POS} run say {marker}")
            try:
                self.wait(fr"\[Server\] {marker}\b", 1)
                return
            except RuntimeError:
                if self.process.poll() is not None:
                    raise
        raise RuntimeError("forced chunk never reached entity-ticking state")

    def check_inventory(self, input_count, output_count, pos=POS, *, require_power=True):
        nbt = self.command(f"data get block {pos} Items", r"following block data")
        for slot, item, count in [(0, "stone", input_count), (1, "stone_slab", output_count)]:
            stacks = [part for part in re.findall(r"\{[^{}]*\}", nbt)
                      if re.search(fr"\bSlot:\s*{slot}b?\b", part)]
            if (len(stacks) != 1 or not re.search(fr'\bid:\s*"minecraft:{item}"', stacks[0])
                or not re.search(fr"\bcount:\s*{count}\b", stacks[0])):
                raise AssertionError(nbt)
        self.command(f"data get block {pos} selected_recipe", re.escape(RECIPE))
        if require_power:
            self.command(f"execute if block {pos} {BLOCK}[powered=true] run say HOPPERWRIGHT_POWERED",
                         r"\[Server\] HOPPERWRIGHT_POWERED")
        print(f"Verified recipe, items and power if requested: {input_count} stone / {output_count} slabs", flush=True)

    def sprint(self, ticks):
        # The console result is the tick completion barrier, not timing guessed from a sleep.
        return self.command(f"tick sprint {ticks}", r"Sprint completed with .*", 25)

    def measure_idle(self):
        # Same chunk, block positions, process and redstone state; no induced hopper/recipe work.
        # ABBA balances first/last positions. Sprint timings are descriptive, not a CI threshold.
        for sample, kind in enumerate(("vanilla", "hopperwright", "hopperwright", "vanilla") * 2, 1):
            block = "minecraft:stonecutter" if kind == "vanilla" else BLOCK
            self.command(f"fill 16384 120 16384 16399 120 16399 {block}", r"(Successfully filled 256 block\(s\)|No blocks were filled)")
            self.sprint(300)
            line = self.sprint(2000)
            print(f"Idle sprint {sample}, {kind}, 256 blocks: {line}", flush=True)

    def verify(self, measure_idle=False):
        self.wait(r"Done \([\d.,]+s\)!", 135)
        self.command("forceload add 16384 16384", r"Marked chunk")
        self.wait_loaded()
        self.command(f"setblock {POS} {BLOCK}", r"Changed the block")
        self.command(f"item replace block {POS} container.0 with minecraft:stone 3", r"Replaced 1 slot")
        self.command(f'data merge block {POS} {{selected_recipe:"{RECIPE}"}}', r"Modified block data")
        self.sprint(10)
        self.command(f"setblock {SIGNAL} minecraft:redstone_block", r"Changed the block")
        self.check_inventory(2, 2)
        self.command("save-all flush", r"Saved the game")
        self.command("forceload remove 16384 16384", r"Unmarked chunk")
        self.wait(r"HOPPERWRIGHT_PROBE_UNLOADED$", 60)
        print("Observed Fabric chunk-unload event, null loaded chunk and no entity ticking.", flush=True)
        self.command("forceload add 16384 16384", r"Marked chunk")
        self.wait_loaded()
        self.sprint(10)
        self.check_inventory(2, 2)
        self.command(f"setblock {SIGNAL} minecraft:air", r"Changed the block")
        self.command(f"setblock {SIGNAL} minecraft:redstone_block", r"Changed the block")
        self.check_inventory(1, 4)
        if measure_idle:
            self.measure_idle()
        self.command("save-all flush", r"Saved the game")

    def verify_restart(self):
        self.wait(r"Done \([\d.,]+s\)!", 135)
        # The existing forceload ticket is part of the same world save; do not rebuild the fixture.
        self.wait_loaded()
        self.sprint(10)
        self.check_inventory(1, 4)

        # Leave room for one more cut while powered. Neither restart nor refilling may create an edge.
        self.command(f"item replace block {POS} container.0 with minecraft:stone 3", r"Replaced 1 slot")
        self.command(f"item replace block {POS} container.1 with minecraft:stone_slab 62", r"Replaced 1 slot")
        self.sprint(10)
        self.check_inventory(3, 62)
        self.command(f"setblock {SIGNAL} minecraft:air", r"Changed the block")
        self.command(f"setblock {SIGNAL} minecraft:redstone_block", r"Changed the block")
        self.check_inventory(2, 64)

        # A fresh edge at capacity uses no input; clearing space while powered must not replay it.
        self.command(f"setblock {SIGNAL} minecraft:air", r"Changed the block")
        self.command(f"setblock {SIGNAL} minecraft:redstone_block", r"Changed the block")
        self.sprint(10)
        self.check_inventory(2, 64)
        self.command(f"item replace block {POS} container.1 with minecraft:stone_slab 62", r"Replaced 1 slot")
        self.sprint(10)
        self.check_inventory(2, 62)
        self.command(f"setblock {SIGNAL} minecraft:air", r"Changed the block")
        self.command(f"setblock {SIGNAL} minecraft:redstone_block", r"Changed the block")
        self.check_inventory(1, 64)



    def prepare_hopper_grid(self, automatic):
        self.command("fill 16384 119 16384 16399 121 16399 minecraft:air",
                     r"(Successfully filled \d+ block\(s\)|No blocks were filled)")
        self.command("setblock 16384 119 16384 minecraft:hopper[facing=down]", r"Changed the block")
        fixture = BLOCK + f'{{selected_recipe:"{RECIPE}"}}' if automatic else "minecraft:stonecutter"
        self.command(f"setblock 16384 120 16384 {fixture}", r"Changed the block")
        source = 'minecraft:hopper[facing=down]{Items:[{Slot:0b,id:"minecraft:stone",count:32}]}'
        self.command(f"setblock 16384 121 16384 {source}", r"Changed the block")
        for axis in ("x", "z"):
            for span in (2, 4, 8):
                x = 16384 + span if axis == "x" else 16384
                z = 16384 + span if axis == "z" else 16384
                last_x = x - 1 if axis == "x" else 16399
                last_z = z - 1 if axis == "z" else 16385
                self.command(f"clone 16384 119 16384 {last_x} 121 {last_z} {x} 119 {z}",
                             r"Successfully cloned")

    def verify_hopper_transfer(self, automatic, pulses):
        def count(pos, item):
            nbt = self.command(f"data get block {pos}", r"following block data")
            stacks = [part for part in re.findall(r"\{[^{}]*\}", nbt)
                      if re.search(rf'\bid:\s*"minecraft:{item}"', part)]
            return sum(int(re.search(r"\bcount:\s*(\d+)", stack).group(1)) for stack in stacks)
        for x, z in ((16384, 16384), (16398, 16384), (16384, 16398), (16398, 16398)):
            feed = count(f"{x} 121 {z}", "stone")
            lower = count(f"{x} 119 {z}", "stone_slab")
            if automatic:
                buffered = count(f"{x} 120 {z}", "stone")
                in_cutter = count(f"{x} 120 {z}", "stone_slab")
                yield_total = lower + in_cutter
                # Both hoppers must transfer; preserve material accounting at all four sentinels.
                if (not 0 <= feed < 32 or lower <= 0 or yield_total % 2 or yield_total > 2 * pulses
                        or feed + buffered + yield_total // 2 != 32):
                    raise RuntimeError(f"hopper transfer/conservation failure: {x},{z}: "
                                       f"source={feed} input={buffered} output={in_cutter} drained={lower}")
                print(f"Hopper sentinels x={x} z={z} fed={32-feed} "
                      f"cuts={yield_total//2} drained={lower} residual_output={in_cutter}", flush=True)
            elif (feed, lower) != (32, 0):
                raise RuntimeError(f"vanilla hopper fixture changed unexpectedly: {feed} stone, {lower} slabs")

    def measure_paced_ticks(self, hoppers=False):
        floor = "16384 120 16384 16399 120 16399"
        signal = "16384 121 16384 16399 121 16399"
        control = "16384 122 16384"
        filled = r"(Successfully filled 256 block\(s\)|No blocks were filled)"
        # Same JVM, same chunks and signal generation, mirrored order reduces warm-up drift.
        order = ("vanilla", "configured", "configured", "vanilla") if hoppers else (
            "vanilla", "idle", "configured", "configured", "idle", "vanilla")
        for trial, scenario in enumerate(order, 1):
            if hoppers:
                self.prepare_hopper_grid(scenario == "configured")
            else:
                self.command(f"fill {floor} minecraft:air", filled)
                self.command(f"fill {signal} minecraft:air", filled)
                fixture = "minecraft:stonecutter" if scenario == "vanilla" else BLOCK
                if scenario == "configured":
                    fixture += f'{{Items:[{{Slot:0b,id:"minecraft:stone",count:64}}],selected_recipe:"{RECIPE}"}}'
                self.command(f"fill {floor} {fixture}", r"Successfully filled 256 block\(s\)")
            self.command(f"setblock {control} minecraft:emerald_block", r"Changed the block")
            line = self.wait(r"HOPPERWRIGHT_TICK_BENCH ", 55)
            self.command(f"setblock {control} minecraft:air", r"Changed the block")
            self.sprint(2)  # Ensure the disabled marker has reset the probe before the next scene.
            match = re.search(r"HOPPERWRIGHT_TICK_BENCH (\d+) (\d+) (\d+) (\[[0-9, ]+\]) (\[[0-9, ]+\])$", line)
            if not match:
                raise RuntimeError(f"unrecognizable tick sample: {line}")
            span, elapsed, pulses = map(int, match.groups()[:3])
            left, right = [json.loads(part) for part in match.groups()[3:]]
            if min(left + right) <= 0 or len(left) != span or len(right) != span or elapsed <= 0:
                raise RuntimeError("vanilla sample ring did not supply two full nonzero windows")
            if pulses != ceil(4 * span / 20) or pulses > 31:
                raise RuntimeError("unexpected clock count or insufficient output capacity")
            if hoppers:
                self.verify_hopper_transfer(scenario == "configured", pulses)
            elif scenario == "configured":
                for pos in ("16384 120 16384", "16399 120 16384", "16384 120 16399", "16399 120 16399"):
                    self.check_inventory(64 - pulses, 2 * pulses, pos, require_power=False)
            ordered = sorted(left + right)
            percentiles = [ordered[ceil(q * len(ordered)) - 1] / 1e6 for q in (0.50, 0.95, 0.99)]
            print(f"Paced tick benchmark trial={trial} scenario={scenario} blocks={64 if hoppers else 256} hoppers={128 if hoppers else 0} "
                  f"samples={len(ordered)} warmup={2 * span} elapsed_ms={elapsed / 1e6:.3f} "
                  f"paced_tps={len(ordered) * 1e9 / elapsed:.3f} clock_pulses_total={pulses} "
                  f"min_ms={ordered[0] / 1e6:.3f} p50_ms={percentiles[0]:.3f} "
                  f"p95_ms={percentiles[1]:.3f} p99_ms={percentiles[2]:.3f} "
                  f"max_ms={ordered[-1] / 1e6:.3f}", flush=True)

    def stop(self):
        self.command("stop", r"Stopping server")
        if self.process.wait(timeout=45) != 0:
            raise RuntimeError("dedicated server failed to stop cleanly")


def run_server(cmd, work, log, scenario):
    with subprocess.Popen(
        cmd, cwd=work, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        encoding="utf-8", errors="replace", text=True
    ) as process:
        server = Server(process, log)
        try:
            scenario(server)
            server.stop()
        finally:
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=20)
                except subprocess.TimeoutExpired:
                    process.kill()
                    process.wait()
            server.thread.join(timeout=3)



def verify_alpha_upgrade(cmd, work, log, current_mod, probe):
    # Use a separate world and the actual released binary; do not generate or edit any NBT files.
    mods = work / "mods"
    release_jar = work / ALPHA_ONE
    subprocess.run(
        ["curl", "-fsSL", "--retry", "2", "--max-time", "50", ALPHA_ONE_URL, "-o", str(release_jar)],
        check=True, timeout=160,
    )
    with release_jar.open("rb") as jar:
        if hashlib.file_digest(jar, "sha256").hexdigest() != ALPHA_ONE_SHA256:
            raise RuntimeError("Published alpha.1 release JAR did not match its pinned SHA-256")
    with current_mod.open("rb") as jar:
        if hashlib.file_digest(jar, "sha256").hexdigest() == ALPHA_ONE_SHA256:
            raise RuntimeError("Upgrade test requires a different candidate JAR than the source release")

    (mods / current_mod.name).unlink()
    (mods / probe.name).unlink()
    shutil.copy2(release_jar, mods / ALPHA_ONE)
    with (work / "server.properties").open("a", encoding="utf-8") as props:
        props.write(f"level-name={UPGRADE_WORLD}\n")
    upgrade_cmd = [arg for arg in cmd if arg != "-Dhopperwright.lifecycleProbe=true"]

    def seed(server):
        server.wait(r"\bhopperwright\s+0\.1\.0-alpha\.1\s*$", 135)
        server.wait(r"Done \([\d.,]+s\)!", 135)
        server.command("forceload add 16384 16384", r"Marked chunk")
        server.wait_loaded()
        server.command(f"setblock {POS} {BLOCK}", r"Changed the block")
        server.command(f"item replace block {POS} container.0 with minecraft:stone 3", r"Replaced 1 slot")
        server.command(f'data merge block {POS} {{selected_recipe:"{RECIPE}"}}', r"Modified block data")
        server.sprint(10)
        server.command(f"setblock {SIGNAL} minecraft:redstone_block", r"Changed the block")
        server.check_inventory(2, 2)
        server.command("save-all flush", r"Saved the game")

    def verify(server):
        server.wait(r"Done \([\d.,]+s\)!", 135)
        server.wait_loaded()
        server.sprint(30)
        # One cut happened before the upgrade; sustained power must not trigger a phantom cut.
        server.check_inventory(2, 2)
        server.command(f"execute if block {SIGNAL} minecraft:redstone_block run say HOPPERWRIGHT_SIGNAL_HELD",
                       r"\[Server\] HOPPERWRIGHT_SIGNAL_HELD")
        server.command(f"setblock {SIGNAL} minecraft:air", r"Changed the block")
        server.command(f"setblock {SIGNAL} minecraft:redstone_block", r"Changed the block")
        server.sprint(30)
        # Exactly one new cut, conserving the original three stone equivalents.
        server.check_inventory(1, 4)

    log.write("\n--- Seed another world with the published, checksum-pinned alpha.1 JAR ---\n")
    log.flush()
    run_server(upgrade_cmd, work, log, seed)
    if not (work / UPGRADE_WORLD / "level.dat").is_file():
        raise RuntimeError("Published alpha did not leave the dedicated upgrade world save")
    (mods / ALPHA_ONE).unlink()
    shutil.copy2(current_mod, mods / current_mod.name)
    log.write("\n--- Install only the candidate JAR and boot the unchanged alpha.1 world in a new JVM ---\n")
    log.flush()
    run_server(upgrade_cmd, work, log, verify)
    print("HOPPERWRIGHT_ALPHA_UPGRADE_PASSED: published alpha.1 to candidate; recipe, inventory and held power preserved.",
          flush=True)


def verify_hopper_chain(server, label, continuous=False):
    # All five containers lie in the same explicitly loaded chunk, without any
    # injected inventory writes except the initial chest seed.
    x, z = (16394, 16394) if continuous else (16390, 16390)
    pos = lambda y: f"{x} {y} {z}"
    source, upper, cutter, lower, sink = [pos(y) for y in (102, 101, 100, 99, 98)]
    signal, lock = f"{x+1} 100 {z}", f"{x-1} 99 {z}"
    total_stone_equivalents = 4

    def place(where, block):
        server.command(f"setblock {where} {block}", r"Changed the block")
    def expect_block(where, block, marker):
        server.command(f"execute if block {where} {block} run say HOPPER_CHAIN_{marker}",
                       rf"\[Server\] HOPPER_CHAIN_{marker}\b", 5)

    def verify_state(stage, powered, enabled, wanted_stone, wanted_slabs):
        expect_block(upper, "minecraft:hopper[facing=down,enabled=true]", "UPPER_ENABLED")
        expect_block(lower, f"minecraft:hopper[facing=down,enabled={str(enabled).lower()}]",
                     "LOWER_ENABLED" if enabled else "LOWER_LOCKED")
        expect_block(cutter, f"{BLOCK}[powered={str(powered).lower()}]",
                     "CUTTER_POWERED" if powered else "CUTTER_OFF")
        stone, slabs = [], []
        for where in (source, upper, cutter, lower, sink):
            nbt = server.command(f"data get block {where}", r"following block data")
            found = {"stone": 0, "stone_slab": 0}
            for stack in re.findall(r"\{[^{}]*\}", nbt):
                item = re.search(r'\bid:\s*"minecraft:(stone|stone_slab)"', stack)
                if item:
                    found[item.group(1)] += int(re.search(r"\bcount:\s*(\d+)", stack).group(1))
            stone.append(found["stone"])
            slabs.append(found["stone_slab"])
        if stone != wanted_stone or slabs != wanted_slabs or sum(stone) * 2 + sum(slabs) != 2 * total_stone_equivalents:
            raise AssertionError(f"{label} {stage}: expected {wanted_stone} stone/{wanted_slabs} slabs,"
                                 f" got {stone}/{slabs} across chest/hopper/cutter/hopper/chest")
        print(f"HOPPER_CHAIN {label} {stage} lower_enabled={enabled} cutter_powered={powered}"
              f" stone={stone} slabs={slabs}", flush=True)

    place(sink, "minecraft:chest")
    place(lower, "minecraft:hopper[facing=down]")
    place(cutter, BLOCK)
    place(upper, "minecraft:hopper[facing=down]")
    place(source, "minecraft:chest")
    server.command(f'item replace block {source} container.0 with minecraft:stone 4', r"Replaced 1 slot")
    mode_data = ",continuous:1b" if continuous else ""
    server.command(f'data merge block {cutter} {{selected_recipe:"{RECIPE}"{mode_data}}}', r"Modified block data")
    server.sprint(120)
    verify_state("loaded", False, True, [0, 0, 4, 0, 0], [0, 0, 0, 0, 0])

    # The conductor beside the cutter is offset from both hoppers.
    place(signal, "minecraft:redstone_block")
    server.sprint(120)
    if continuous:
        verify_state("continuous_held", True, True, [0, 0, 0, 0, 0], [0, 0, 0, 0, 8])
        # Fill the real output buffer with the vanilla drain locked. Feed a
        # second batch while the cutter remains powered; no new rising edge.
        place(lock, "minecraft:redstone_block")
        total_stone_equivalents += 35
        server.command(f"item replace block {source} container.0 with minecraft:stone 35", r"Replaced 1 slot")
        server.sprint(400)
        verify_state("continuous_backpressure", True, False, [0, 0, 3, 0, 0], [0, 0, 64, 0, 8])
        # Unlocking only the hopper resumes both drain and processing. This
        # proves the real extraction wakeup, not merely a direct slot edit.
        place(lock, "minecraft:air")
        server.sprint(700)
        verify_state("continuous_resumed", True, True, [0, 0, 0, 0, 0], [0, 0, 0, 0, 78])
        place(signal, "minecraft:air")
        verify_state("continuous_released", False, True, [0, 0, 0, 0, 0], [0, 0, 0, 0, 78])
        print(f"HOPPERWRIGHT_CONTINUOUS_HOPPER_CHAIN_PASSED {label}", flush=True)
        return
    verify_state("isolated_held", True, True, [0, 0, 3, 0, 0], [0, 0, 0, 0, 2])
    place(signal, "minecraft:air")
    server.sprint(30)
    verify_state("isolated_released", False, True, [0, 0, 3, 0, 0], [0, 0, 0, 0, 2])

    # Separately power the lower hopper exactly as ordinary vanilla redstone
    # can do. Its block state, not assumptions about layout, must prove lock.
    place(lock, "minecraft:redstone_block")
    verify_state("lock_only", False, False, [0, 0, 3, 0, 0], [0, 0, 0, 0, 2])
    place(signal, "minecraft:redstone_block")
    server.sprint(120)
    verify_state("locked_held", True, False, [0, 0, 2, 0, 0], [0, 0, 2, 0, 2])
    place(lock, "minecraft:air")
    server.sprint(120)
    # With cutter still powered, removing only the hopper lock drains the saved
    # output but must not fabricate another rising edge.
    verify_state("unlock_while_held", True, True, [0, 0, 2, 0, 0], [0, 0, 0, 0, 4])
    place(signal, "minecraft:air")
    place(signal, "minecraft:redstone_block")
    place(signal, "minecraft:air")
    server.sprint(120)
    verify_state("fresh_pulse_and_release", False, True, [0, 0, 1, 0, 0], [0, 0, 0, 0, 6])
    print(f"HOPPERWRIGHT_HOPPER_CHAIN_PASSED {label}", flush=True)


def verify_alpha_two_hopper_chain(cmd, work, log, current_mod):
    rel_name = "hopperwright-0.1.0-alpha.2.jar"
    rel_url = "https://github.com/Beykus-Y/Hopperwright/releases/download/v0.1.0-alpha.2/" + rel_name
    expected = "9adfc8c1b3829f3327a8cc83461503eff60c9b1edf6ff0de1c127b0e1327a5ce"
    jar = work / rel_name
    subprocess.run(["curl", "-fsSL", "--retry", "2", "--max-time", "50", rel_url, "-o", str(jar)],
                   check=True, timeout=160)
    with jar.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != expected:
            raise RuntimeError("Published alpha.2 release JAR did not match its pinned SHA-256")
    mods = work / "mods"
    (mods / current_mod.name).unlink()
    shutil.copy2(jar, mods / rel_name)
    with (work / "server.properties").open("a", encoding="utf-8") as props:
        props.write("level-name=alpha2-hopper-chain\n")
    release_cmd = [arg for arg in cmd if arg != "-Dhopperwright.lifecycleProbe=true"]

    def scenario(server):
        server.wait(r"\bhopperwright\s+0\.1\.0-alpha\.2\s*$", 135)
        server.wait(r"Done \([\d.,]+s\)!", 135)
        server.command("forceload add 16384 16384", r"Marked chunk")
        server.wait_loaded()
        verify_hopper_chain(server, "published-alpha.2")
    run_server(release_cmd, work, log, scenario)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mod", type=Path)
    parser.add_argument("fabric_api", type=Path)
    parser.add_argument("probe", type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--measure-ticks", action="store_true", help="run non-gating normally paced tick sample comparison")
    parser.add_argument("--benchmark-hoppers", action="store_true", help="compare two matched real hopper fixtures")
    parser.add_argument("--measure-idle", action="store_true", help="run an optional non-gating idle sprint comparison")
    parser.add_argument("--local-knot-classpath", help="use cached exact-version jars instead of launcher download")
    parser.add_argument("--local-minecraft-jar", help="cached Minecraft server jar, absolute path")
    args = parser.parse_args()
    if args.benchmark_hoppers and not args.measure_ticks:
        parser.error("--benchmark-hoppers requires --measure-ticks")
    if bool(args.local_knot_classpath) != bool(args.local_minecraft_jar):
        parser.error("Provide both local Java classpath and Minecraft server jar, or neither.")
    path = Path("build/dedicated-lifecycle.log").resolve()
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="hopperwright-lifecycle-") as directory:
        work = Path(directory)
        mods = work / "mods"
        mods.mkdir()
        for jar in (args.mod, args.fabric_api, args.probe):
            shutil.copy2(jar, mods / jar.name)
        (work / "eula.txt").write_text("eula=true\n", encoding="utf-8")
        (work / "server.properties").write_text(
            "server-ip=127.0.0.1\nserver-port=0\nenable-query=false\nenable-rcon=false\n"
            "level-type=minecraft:flat\nview-distance=3\nsimulation-distance=3\n"
            "pause-when-empty-seconds=-1\nlevel-seed=172731\n", encoding="utf-8")
        cmd = [args.java, "-Xmx2G", "-Dhopperwright.lifecycleProbe=true"]
        if args.measure_ticks:
            cmd += ["-Dhopperwright.tickBenchmark=true"]
            if args.benchmark_hoppers:
                cmd += ["-Dhopperwright.benchmarkHoppers=true"]
        if args.local_knot_classpath:
            cmd += ["-Dfabric.gameJarPath=" + args.local_minecraft_jar, "-cp", args.local_knot_classpath,
                    "net.fabricmc.loader.impl.launch.knot.KnotServer", "nogui"]
        else:
            subprocess.run(["curl", "-fsSL", "--retry", "2", URL, "-o", str(work / "fabric-server.jar")],
                           check=True, timeout=100)
            cmd += ["-jar", "fabric-server.jar", "nogui"]
        with path.open("w", encoding="utf-8") as log:
            assert_release_chain = not (args.local_knot_classpath or args.measure_ticks or args.measure_idle)
            def first_process(server):
                server.verify(args.measure_idle)
                if assert_release_chain:
                    verify_hopper_chain(server, "candidate")
                    verify_hopper_chain(server, "candidate", continuous=True)
            run_server(cmd, work, log, first_process)
            if not (work / "world" / "level.dat").is_file():
                raise RuntimeError("first process did not leave a world save")
            log.write("\n--- Start a new dedicated JVM using the unchanged world save ---\n")
            log.flush()
            def second_process(server):
                server.verify_restart()
                if args.measure_ticks:
                    server.measure_paced_ticks(args.benchmark_hoppers)
            run_server(cmd, work, log, second_process)
            if assert_release_chain:
                verify_alpha_upgrade(cmd, work, log, args.mod, args.probe)
                verify_alpha_two_hopper_chain(cmd, work, log, args.mod)
    print("Physical unload/reload and dedicated process restart preserved inventory, selected recipe and latch.")
    print("Verified no phantom/catch-up cuts, no consumption at full output, and exactly one cut on each valid edge.")


if __name__ == "__main__":
    main()
