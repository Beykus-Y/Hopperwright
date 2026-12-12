"""Black-box packaged server acceptance for physical chunk lifecycle and saved-world restart."""
import argparse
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

    def check_inventory(self, input_count, output_count):
        nbt = self.command(f"data get block {POS} Items", r"following block data")
        for slot, item, count in [(0, "stone", input_count), (1, "stone_slab", output_count)]:
            stacks = [part for part in re.findall(r"\{[^{}]*\}", nbt)
                      if re.search(fr"\bSlot:\s*{slot}b?\b", part)]
            if (len(stacks) != 1 or not re.search(fr'\bid:\s*"minecraft:{item}"', stacks[0])
                or not re.search(fr"\bcount:\s*{count}\b", stacks[0])):
                raise AssertionError(nbt)
        self.command(f"data get block {POS} selected_recipe", re.escape(RECIPE))
        self.command(f"execute if block {POS} {BLOCK}[powered=true] run say HOPPERWRIGHT_POWERED",
                     r"\[Server\] HOPPERWRIGHT_POWERED")
        print(f"Verified recipe, powered state, and items: {input_count} stone / {output_count} slabs", flush=True)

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


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mod", type=Path)
    parser.add_argument("fabric_api", type=Path)
    parser.add_argument("probe", type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--measure-idle", action="store_true", help="run an optional non-gating idle sprint comparison")
    parser.add_argument("--local-knot-classpath", help="use cached exact-version jars instead of launcher download")
    parser.add_argument("--local-minecraft-jar", help="cached Minecraft server jar, absolute path")
    args = parser.parse_args()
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
        if args.local_knot_classpath:
            cmd += ["-Dfabric.gameJarPath=" + args.local_minecraft_jar, "-cp", args.local_knot_classpath,
                    "net.fabricmc.loader.impl.launch.knot.KnotServer", "nogui"]
        else:
            subprocess.run(["curl", "-fsSL", "--retry", "2", URL, "-o", str(work / "fabric-server.jar")],
                           check=True, timeout=100)
            cmd += ["-jar", "fabric-server.jar", "nogui"]
        with path.open("w", encoding="utf-8") as log:
            run_server(cmd, work, log, lambda server: server.verify(args.measure_idle))
            if not (work / "world" / "level.dat").is_file():
                raise RuntimeError("first process did not leave a world save")
            log.write("\n--- Start a new dedicated JVM using the unchanged world save ---\n")
            log.flush()
            run_server(cmd, work, log, Server.verify_restart)
    print("Physical unload/reload and dedicated process restart preserved inventory, selected recipe and latch.")
    print("Verified no phantom/catch-up cuts, no consumption at full output, and exactly one cut on each valid edge.")


if __name__ == "__main__":
    main()
