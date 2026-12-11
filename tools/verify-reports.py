from pathlib import Path
import xml.etree.ElementTree as ET


def count(files, name_prefix=None):
    cases = [case for f in files for case in ET.parse(f).getroot().iter("testcase")]
    if name_prefix is not None:
        cases = [case for case in cases if case.attrib.get("name", "").startswith(name_prefix)]
    if any(case.find("failure") is not None or case.find("error") is not None for case in cases):
        raise SystemExit("test failures in the report")
    return sum(case.find("skipped") is None for case in cases)


unit = count(Path("build/test-results/test").glob("TEST-*.xml"))
game = count([Path("build/gametest.xml")], "hopperwright-test:")
assert unit >= 5 and game >= 10, f"missing coverage: unit={unit}, server={game}"
print(f"Verified executed tests: {unit} unit, {game} server")
