"""Stage only the final signed APK and its public metadata for the Stable channel."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
ASSET = lambda version: f"WaxyTV v{version}.apk"
URL = lambda version: f"https://github.com/Howaitorufu/WaxyTV/releases/download/v{version}/WaxyTV%20v{version}.apk"
TEST_CERT = "b0acb86e02ea9beeedd3f4c4e032ce3894d6c3b8b4a8d9242ad6b91d9b900fa7"

def require(condition, reason):
    if not condition:
        raise SystemExit(reason)

def run(*args):
    return subprocess.check_output(args, encoding="utf-8", errors="replace")

def prepare():
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=Path)
    parser.add_argument("--tools", type=Path, required=True)
    parser.add_argument("--out", type=Path, default=ROOT / "dist" / "update")
    parser.add_argument("--tag")
    parser.add_argument("--test-only", action="store_true")
    parser.add_argument("--previous", type=Path)
    args = parser.parse_args()
    apk = args.apk.resolve()
    def badging(path):
        result = run(args.tools / "aapt", "dump", "badging", path)
        match = re.search(r"package: name='fr\.waxy\.iptv' versionCode='(\d+)' versionName='(\d+\.\d+\.\d+)'",result)
        require(match, "Wrong package or version")
        require("sdkVersion:'23'" in result and "leanback-launchable-activity:" in result, "Invalid minSdk or TV launcher")
        require("native-code:" not in result, "Unexpected ABI restriction")
        return int(match[1]),match[2],result
    code,name,manifest = badging(apk)
    tree=run(args.tools/"aapt","dump","xmltree",apk,"AndroidManifest.xml")
    # AGP shortens resource filenames in optimized release packages.
    resources=run(args.tools/"aapt","dump","--values","resources",apk)
    entry=re.search(r'fr\.waxy\.iptv:xml/update_paths: t=.*\n\s*\(string\d*\) "([^"]+)"',resources)
    require(entry,"Cannot locate provider paths in compiled resources")
    paths=run(args.tools/"aapt","dump","xmltree",apk,entry[1])
    require("android.permission.REQUEST_INSTALL_PACKAGES" in tree and
            "fr.waxy.update.UpdateProvider" in tree and "fr.waxy.iptv.updates" in tree and
            "android.support.FILE_PROVIDER_PATHS" in tree and
            "cache-path" in paths and 'path="updates/"' in paths, "Missing installer configuration")
    require(code>0 and (not args.tag or args.tag=="v"+name), "Tag/version mismatch")
    if args.previous:
        previous,old_name,_=badging(args.previous)
        require(code>previous or (code==previous and name==old_name),"Refusing older versionCode")
    cert = run("java","-jar",args.tools/"lib/apksigner.jar","verify","--verbose","--print-certs",apk)
    fingerprints = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]+)", cert)
    if args.previous:
        old_cert = run("java","-jar",args.tools/"lib/apksigner.jar","verify","--print-certs",args.previous)
        old_fingerprints = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]+)", old_cert)
        require(len(fingerprints)==1 and old_fingerprints==fingerprints, "Production certificate changed")
        print("Signing certificate identical to previous release",old_name,"->",name)
    expected = os.environ.get("WAXY_CERT_SHA256","").replace(":","").strip().lower()
    if args.test_only:
        expected = TEST_CERT
    else:
        require("application-debuggable" not in manifest and "CN=Android Debug" not in cert and expected!=TEST_CERT,
                "Debug signing is forbidden in production")
        require(args.tag, "Release tag required")
    require(re.fullmatch("[0-9a-f]{64}",expected) and fingerprints==[expected],"Unexpected signing certificate")
    require("v1 scheme (JAR signing): true" in cert and "v2 scheme (APK Signature Scheme v2): true" in cert, "Missing v1 or v2")
    run(args.tools/"zipalign","-c","4",apk)
    with zipfile.ZipFile(apk) as z:
        require(z.testzip() is None and not any(n.endswith(".so") for n in z.namelist()),"Corrupt or ABI-specific APK")
    lines=(ROOT/"RELEASE_NOTES.md").read_text(encoding="utf-8-sig").splitlines()
    notes=[line[2:].strip() for line in lines if line.startswith("- ")]
    require(0<len(notes)<=100 and all(0<len(line)<=2000 for line in notes) and
            all(not line.strip() or line.startswith("- ") for line in lines), "Use one Markdown bullet per note")
    size=apk.stat().st_size
    require(0<size<=256*1024*1024,"APK exceeds application limit")
    digest=hashlib.sha256(apk.read_bytes()).hexdigest()
    data=dict(versionCode=code,versionName=name,minSdk=23,apkUrl=URL(name),sha256=digest,
              size=size,releaseNotes=notes,mandatory=False)
    asset=ASSET(name)
    payload=(json.dumps(data,ensure_ascii=False,indent=2)+"\n").encode()
    require(len(payload)<=65536,"Manifest too large")
    out=args.out.resolve()
    out.mkdir(parents=True,exist_ok=True)
    require(all(p.name in {asset,"latest.json"} and not p.is_symlink() for p in out.iterdir()),"Use a dedicated empty output directory")
    if apk!=out/asset:
        shutil.copyfile(apk,out/asset)
    require(hashlib.sha256((out/asset).read_bytes()).hexdigest()==digest,"Copy failed")
    (out/"latest.json").write_bytes(payload)
    print("TEST ONLY" if args.test_only else "Stable", name,code,size,digest)

if __name__=="__main__":
    prepare()
