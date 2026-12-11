"""Boot the release JAR in a fresh Fabric dedicated server, not a dev run."""
from pathlib import Path
import queue
import re
import shutil
import subprocess
import sys
import tempfile
import threading
import time

mod, fabric_api = [Path(arg).resolve(strict=True) for arg in sys.argv[1:]]
launcher_url = (
    "https://meta.fabricmc.net/v2/versions/loader/26.4/0.20.1/1.1.2/server/jar"
)
output = Path("build/dedicated-smoke.log").resolve()
output.parent.mkdir(parents=True, exist_ok=True)
with tempfile.TemporaryDirectory(prefix="hopperwright-server-") as directory:
    work = Path(directory)
    mods = work / "mods"
    mods.mkdir()
    for jar_path in (mod, fabric_api):
        shutil.copy2(jar_path, mods / jar_path.name)
    subprocess.run(["curl", "-fsSL", "--retry", "2", launcher_url, "-o", str(work / "fabric-server.jar")],
                   check=True, timeout=100)
    (work / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (work / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nenable-query=false\n"
        "enable-rcon=false\nview-distance=3\nsimulation-distance=3\n", encoding="utf-8")
    cmd = ["java", "-Xmx2G", "-jar", "fabric-server.jar", "nogui"]
    with output.open("w", encoding="utf-8") as log, subprocess.Popen(
        cmd, cwd=work, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace"
    ) as server:
        lines = queue.Queue()
        def relay():
            for line in server.stdout:
                log.write(line)
                log.flush()
                lines.put(line)
            lines.put(None)

        thread = threading.Thread(target=relay, daemon=True)
        thread.start()
        ready = False
        loaded = False
        stop_seen = False
        deadline = time.monotonic() + 180
        try:
            while time.monotonic() < deadline:
                line = lines.get(timeout=max(0.1, deadline - time.monotonic()))
                if line is None:
                    break
                loaded |= bool(re.search(r"\bhopperwright\s+\d", line, re.I))
                if not ready and re.search(r'Done \([\d.,]+s\)!', line):
                    ready = True
                    server.stdin.write("stop\n")
                    server.stdin.flush()
                stop_seen |= "Stopping server" in line
        except queue.Empty:
            pass
        finally:
            if server.poll() is None and not (ready and stop_seen):
                server.terminate()
            try:
                code = server.wait(timeout=30)
            except subprocess.TimeoutExpired:
                server.kill()
                code = server.wait()
            thread.join(timeout=5)
        if not (loaded and ready and stop_seen and code == 0):
            print(output.read_text(encoding="utf-8")[-9000:], file=sys.stderr)
            raise SystemExit(f"dedicated smoke failed: mod loaded={loaded}, ready={ready}, stopped={stop_seen}, exit={code}")
print("Release JAR loaded on Fabric dedicated server, reached readiness, and stopped cleanly.")
