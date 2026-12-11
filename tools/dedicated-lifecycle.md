# Packaged dedicated-server chunk lifecycle

Run on Java 25 with the release JAR, Fabric API for 26.4 and a separately packaged test probe:

```sh
./gradlew --no-daemon build lifecycleProbeJar
python3 tools/dedicated-lifecycle.py build/libs/hopperwright-0.1.0-alpha.1.jar \
  /path/to/fabric-api-0.169.3+26.4.jar build/test-probe/hopperwright-0.1.0-alpha.1-lifecycle-probe.jar
```

The test boots a fresh, disposable loopback-only dedicated server. It force-loads a remote
chunk away from spawn, fills and configures the machine, then raises the signal. The
first cut leaves two stone and two slabs. It flushes saves, removes the sole forced
chunk and awaits both the Fabric unload event and a subsequent level-tick observation
of a null loaded chunk and no entity ticking at the target. An `execute unless loaded`
predicate alone would not prove an unload. The probe does not add tickets or read
machine state across the boundary. The harness forces the same chunk to load without
restarting the process, waits for entity ticking and ensures the recipe, item counts
and high latch remain unchanged. After a genuine low→high edge, there must be exactly
one stone and four slabs. All stages use bounded event/command barriers; wall-clock
delays are not used as passing evidence. The test stops the server and checks its exit
status. The observer is only in the test JAR, not in the distributed mod.

To collect an optional descriptive idle sample, add `--measure-idle`. It compares
256 vanilla and 256 Hopperwright stonecutters on the same positions and forced chunk
in one Java process, ordered ABBA twice. Each batch warms 300 ticks, then reports the
vanilla `tick sprint` mean over 2,000 ticks. This measures **total** tick execution
time, including vanilla/server activity, not per-machine cost or normal 20 TPS
latency. There are no players, hoppers, or recipe work in the 256-machine sample;
it does not establish a performance upper bound or active-load/percentile numbers.
Use these measurements for smoke evidence only; they are not a CI timing threshold.
