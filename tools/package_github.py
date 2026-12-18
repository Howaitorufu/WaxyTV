"""Package only source files for importing the FireTV project into GitHub."""
from pathlib import Path
import re
import zipfile

root = Path(__file__).resolve().parents[1]
version = re.search(r"versionName\s+'(\d+\.\d+\.\d+)'", (root / "app/build.gradle").read_text(encoding="utf8"))[1]
out = root / "dist" / f"WaxyTV-{version}-GitHub.zip"
out.parent.mkdir(exist_ok=True)
fixed = [
    ".github/workflows/stable.yml", ".github/workflows/video.yml", ".gitattributes", ".gitignore",
    "AGENTS.md", "GITHUB_STABLE.md", "README.md", "RELEASE_NOTES.md",
    "STABILISATION.md", "stable-channel.txt", "gradlew", "gradlew.bat",
    "build-tv.ps1", "tools/import-test-apk.ps1", "app/build.gradle", "gradle.properties",
    "settings.gradle", "gradle/wrapper/gradle-wrapper.jar",
    "gradle/wrapper/gradle-wrapper.properties",
]
files = [root / name for name in fixed]
files += [p for p in (root / "tools").glob("*") if p.suffix in {".py", ".gradle"}]
files += [p for p in (root / "app/src").rglob("*") if p.suffix in {".kt", ".xml"}]
private = re.compile(rb"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|github_pat_[A-Za-z0-9_]{20,}|gh[pousr]_[A-Za-z0-9]{30,}")
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as archive:
    for path in files:
        content = path.read_bytes()
        if private.search(content):
            raise SystemExit(f"Possible private material in {path.relative_to(root)}")
        archive.write(path, path.relative_to(root).as_posix())
with zipfile.ZipFile(out) as archive:
    if archive.testzip() is not None:
        raise SystemExit("Corrupt source archive")
    for path in files:
        if archive.read(path.relative_to(root).as_posix()) != path.read_bytes():
            raise SystemExit(f"Archive mismatch: {path}")
print(f"Verified {len(files)} source files: {out}")
