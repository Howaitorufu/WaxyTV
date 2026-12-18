"""Check delivered APK, output metadata and the manifests used for merging."""
import sys, re, zipfile, hashlib
from pathlib import Path
from xml.etree import ElementTree as ET
apk = Path(sys.argv[1])
logs = Path("app/build/verified/outputs/logs/manifest-merger-platform-debug-report.txt")
report = logs.read_text(encoding="utf-8")
rows = set()
for lib, path in re.findall(r"from \[([^\]]+)\] (.*?AndroidManifest\.xml)(?::\d+.*)?$",report,re.M):
    manifest = ET.parse(path).getroot()
    sdk = manifest.find("uses-sdk")
    level = int(sdk.get("{http://schemas.android.com/apk/res/android}minSdkVersion","1")) if sdk is not None else 1
    assert level <= 23, (lib,level)
    rows.add((lib,level))
assert rows, "Missing manifest data"
Path("dist").mkdir(exist_ok=True)
Path("dist/dependencies.csv").write_text("Library,MinSdk\n"+"".join(f"{lib},{level}\n" for lib,level in sorted(rows)),encoding="utf8")
with zipfile.ZipFile(apk) as z:
    assert z.testzip() is None
    assert not [name for name in z.namelist() if name.endswith(".so")]
    dex=b"".join(z.read(name) for name in z.namelist() if name.endswith(".dex"))
    assert b"Lfr/waxy/player/PlatformPlayer;" in dex
    assert b"Landroid/media/MediaPlayer;" in dex
    assert b"Landroidx/media3/exoplayer/ExoPlayer;" not in dex
print(f"{len(rows)} Android manifests, max library minSdk {max(n for _,n in rows)}, APK {apk.stat().st_size} bytes, SHA256 {hashlib.sha256(apk.read_bytes()).hexdigest()}")
