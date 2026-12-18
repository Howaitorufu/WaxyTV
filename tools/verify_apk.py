"""Check the real release artifact including all multidex class definitions."""
from pathlib import Path
import re
import struct
import subprocess
import sys
import zipfile


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def classes(dex):
    def u32(offset):
        return struct.unpack_from("<I", dex, offset)[0]
    strings, types = u32(60), u32(68)
    count, start = u32(96), u32(100)
    for i in range(count):
        index = u32(start + 32*i)
        offset = u32(strings + 4*u32(types + 4*index))
        while dex[offset] & 128:
            offset += 1
        yield dex[offset+1:dex.index(b"\0", offset+1)]


apk = Path(sys.argv[1])
badging = subprocess.check_output([sys.argv[2], "dump", "badging", apk], encoding="utf8")
config = (Path(__file__).resolve().parents[1] / "app/build.gradle").read_text(encoding="utf8")
version = re.search(r"versionName '([0-9.]+)'", config)[1]
code = re.search(r"versionCode (\d+)", config)[1]
for entry in (f"name='fr.waxy.iptv' versionCode='{code}' versionName='{version}'",
              "sdkVersion:'23'", "leanback-launchable-activity:", f"application-label:'WaxyTV v{version}'"):
    require(entry in badging, f"Missing {entry}")
require("application-debuggable" not in badging, "Debug build")
with zipfile.ZipFile(apk) as archive:
    require(archive.testzip() is None, "Corrupt APK")
    dex = [archive.read(n) for n in archive.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
    defined = {name for data in dex for name in classes(data)}
    for name in (b"fr/waxy/player/Backend", b"fr/waxy/player/PlatformPlayer",
                 b"androidx/media3/exoplayer/ExoPlayer", b"androidx/media3/exoplayer/DefaultRenderersFactory",
                 b"androidx/media3/exoplayer/hls/HlsMediaSource", b"androidx/media3/exoplayer/dash/DashMediaSource",
                 b"androidx/media3/ui/PlayerView"):
        require(b"L"+name+b";" in defined, f"Missing class {name}")
    require(any(b"Landroid/media/MediaPlayer;" in data for data in dex), "Missing MediaPlayer")
print(f"WaxyTV v{version} ({code}) SDK 23 TV, Media3, HLS, DASH, UI and MediaPlayer OK")
