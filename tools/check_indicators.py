"""Find calls to the incompatible Material3 indicators in Waxy DEX code."""
import re
import struct
import sys
import zipfile

def calls(dex):
    def u32(offset):
        return struct.unpack_from("<I", dex, offset)[0]

    def leb(offset):
        n = shift = 0
        while True:
            byte = dex[offset]
            offset += 1
            n |= (byte & 127) << shift
            if byte < 128:
                return n, offset
            shift += 7

    def string(index):
        _, start = leb(u32(u32(60) + index * 4))
        return dex[start:dex.index(b'\0', start)].decode("utf8", "replace")

    def type_name(index):
        return string(u32(u32(68) + index * 4))

    targets = {}
    for i in range(u32(88)):
        cls, _, name = struct.unpack_from("<HHI", dex, u32(92) + 8*i)
        if type_name(cls) == "Landroidx/compose/material3/ProgressIndicatorKt;":
            targets[i] = string(name)
    if not targets:
        return
    for i in range(u32(96)):
        offset = u32(100) + i*32
        owner = type_name(u32(offset))
        pos = u32(offset + 24)
        if not pos or not owner.startswith("Lfr/waxy/"):
            continue
        static, pos = leb(pos)
        instance, pos = leb(pos)
        direct, pos = leb(pos)
        virtual, pos = leb(pos)
        for _ in range((static + instance)*2):
            _, pos = leb(pos)
        for _ in range(direct + virtual):
            _, pos = leb(pos)
            _, pos = leb(pos)
            code, pos = leb(pos)
            if not code:
                continue
            start = code + 16
            instructions = dex[start:start + 2*u32(code + 12)]
            for m in re.finditer(rb"[\x71\x77].(..)..", instructions, re.S):
                method = int.from_bytes(m[1], "little")
                if m.start() % 2 == 0 and method in targets:
                    yield owner, targets[method]

with zipfile.ZipFile(sys.argv[1]) as apk:
    hits = [hit for name in apk.namelist() if re.fullmatch(r"classes\d*\.dex", name)
            for hit in calls(apk.read(name))]
for owner, method in hits:
    print(owner, method)
print("Material3 indicator references:", len(hits))
sys.exit(int(bool(hits)))
