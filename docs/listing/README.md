# Hopperwright alpha.2 listing kit

Draft material, not submitted. [English-first and Russian copy](HOPPERWRIGHT.md) ·
[Separate 400×400 avatar](hopperwright-avatar-400.png)

**GitHub:** [v0.1.0-alpha.2](https://github.com/Beykus-Y/Hopperwright/releases/tag/v0.1.0-alpha.2) ·
[hopperwright-0.1.0-alpha.2.jar](https://github.com/Beykus-Y/Hopperwright/releases/download/v0.1.0-alpha.2/hopperwright-0.1.0-alpha.2.jar) ·
[SHA256SUMS.txt](https://github.com/Beykus-Y/Hopperwright/releases/download/v0.1.0-alpha.2/SHA256SUMS.txt)

For a future CurseForge listing subject to approval, use the exact verified
JAR as **Alpha**, tag Fabric / Minecraft Java 26.4, declare Fabric API required,
select MIT, and keep external file-download links out of the platform copy.
Use the release changelog, not unreleased changes from main. Do not mark the
file Release to bypass alpha-only listing limitations. See the [official
moderation policy](https://support.curseforge.com/support/solutions/articles/9000197279-moderation-policies)
and [submission guide](https://support.curseforge.com/support/solutions/articles/9000197241-creating-and-submitting-a-project).

## Verified alpha and real captures

Tag v0.1.0-alpha.2 points to `514cb6050a7893e43345f3506ad1ed0b778015ba`.
[Build and dedicated checks](https://github.com/Beykus-Y/Hopperwright/actions/runs/48894693855)
and [integrated client smoke](https://github.com/Beykus-Y/Hopperwright/actions/runs/48894693716)
passed on that commit. The latter runs a real integrated client from the same
source, not two authenticated online clients. The dedicated and integrated
checks are separate; neither demonstrates two clients joining the same
online-mode dedicated server.

I inspected both original 854×480 PNGs in the [exact client CI artifact](https://github.com/Beykus-Y/Hopperwright/actions/runs/48894693716/artifacts/16583094151).
They show the actual block in an otherwise empty test world, not a hopper build
or observed material movement. They can support a modest “block appearance”
gallery entry with that caption. Do not use them to demonstrate automation or
networked play. The source artifact may expire; retain its original PNGs before
publishing if needed. A separate real demonstration with visible input hopper,
output hopper/chest and redstone pulse remains needed for a gameplay showcase.

- `hopperwright_powered.png` SHA-256 `30bdfeb68913c1e8052ac7e99b522752f790e3bd7782572f2345f2ad92802d77`
- `hopperwright_unpowered.png` SHA-256 `16e5bf567f43a496ffa16be4be2bf92c06028ac09d6f0750e26bdec420fa1dac`

## Avatar source

Derived only from the [128×128 project icon](../../src/main/resources/assets/hopperwright/icon.png),
Git blob `14dfddc7e32130eeac5348b8ea2ba36347882d00`; see [NOTICE](../../NOTICE.md)
and [MIT LICENSE](../../LICENSE). Apply nearest-neighbor 3× scaling (384×384)
and center on a neutral opaque 400×400 square, with 8 pixels of placement margin.
No third-party artwork. This avatar is not a gameplay image.

```python
from PIL import Image

source = Image.open("src/main/resources/assets/hopperwright/icon.png").convert("RGBA")
assert source.size == (128, 128)
canvas = Image.new("RGBA", (400, 400), "#20252a")
canvas.alpha_composite(source.resize((384, 384), Image.Resampling.NEAREST), (8, 8))
canvas.convert("RGB").save("docs/listing/hopperwright-avatar-400.png", optimize=True)
```
