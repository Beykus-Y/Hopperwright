#!/usr/bin/env python3
"""Generate the project's original opaque 16x block art and its 128x icon."""
from pathlib import Path
import struct
import zlib

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/hopperwright"


def png(path, size, pixels):
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))
    path.parent.mkdir(parents=True, exist_ok=True)
    raw = b"".join(b"\0" + bytes(c for x in range(size) for c in pixels(x, y)) for y in range(size))
    header = struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


def shaded(base, x, y):
    light = ((x * 19 + y * 29 + x * y * 13 + (x ^ y) * 37) % 17) - 8
    return tuple(c + light for c in base)


def side(x, y, powered=False):
    if (x, y) in ((1, 2), (14, 2), (1, 13), (14, 13)):
        return (174, 160, 130)
    if x == 0 or y in (0, 14):
        return shaded((116, 113, 109), x, y)
    if x == 15 or y in (6, 15):
        return shaded((49, 47, 45), x, y)
    if 3 <= x <= 12 and 8 <= y <= 12:
        if x in (3, 12) or y in (8, 12):
            return (34, 31, 31)
        if 6 <= x <= 9 and y == 10:
            return (226, 98, 53) if powered else (88, 52, 45)
        return shaded((66, 64, 62), x, y)
    return shaded((99, 95, 92) if y < 6 else (123, 108, 91), x, y)


def top(x, y):
    if x in (0, 15) or y in (0, 15):
        return shaded((83, 80, 77), x, y)
    dx, dy = 2*x-15, 2*y-15
    radius = dx*dx + dy*dy
    if radius <= 65:
        if radius <= 8:
            return (75, 58, 46)
        return shaded((183, 184, 176) if x + y < 15 else (144, 150, 146), x, y)
    if radius <= 110 and (x + y) % 3 != 0:
        return shaded((141, 146, 142), x, y)
    if 4 <= x <= 11 and 2 <= y <= 13:
        return shaded((48, 47, 45), x, y)
    return shaded((105, 101, 96), x, y)


for name, image in (
    ("cutter_top", top),
    ("cutter_side", side),
    ("cutter_side_on", lambda x, y: side(x, y, True)),
    ("cutter_bottom", lambda x, y: shaded((72, 70, 67), x, y)),
):
    png(ROOT / "textures/block" / f"{name}.png", 16, image)


def icon(x, y):
    x, y = x // 8, y // 8
    if x in (0, 15) or y in (0, 15):
        return (36, 27, 24)
    if x in (1, 14) or y in (1, 14):
        return (158, 111, 58)
    if 5 <= x <= 10 and 11 <= y <= 12:
        return (218, 91, 48)
    return top(x, y)


png(ROOT / "icon.png", 128, icon)
