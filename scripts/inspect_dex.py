"""Read DEX declarations/const-string references without modifying the APK.
Usage: python scripts/inspect_dex.py base.apk --strings DanmakuMask
       python scripts/inspect_dex.py base.apk --class some.package.Class
"""
import argparse
from pathlib import Path
import struct
import zipfile


def uleb(data, offset):
    value = shift = 0
    while True:
        byte = data[offset]
        offset += 1
        value |= (byte & 127) << shift
        if not byte & 128:
            return value, offset
        shift += 7


def scan(path, class_name=None, needle=None, calls=None, method=None, expected=None):
    found = set()
    expected_classes = {s.split('#')[0] for s in expected} if expected else None
    with zipfile.ZipFile(path) as apk:
        for filename in apk.namelist():
            if not filename.endswith('.dex'):
                continue
            data = apk.read(filename)
            pair = lambda offset: struct.unpack_from('<II', data, offset)
            sc, so = pair(56)
            strings = []
            for i in range(sc):
                p = struct.unpack_from('<I', data, so + 4 * i)[0]
                _, p = uleb(data, p)
                strings.append(data[p:data.index(0, p)].decode('utf-8', 'replace'))
            tc, to = pair(64)
            types = [strings[struct.unpack_from('<I', data, to + i * 4)[0]] for i in range(tc)]
            pc, po = pair(72)
            protos = []
            for i in range(pc):
                _, ret, args = struct.unpack_from('<III', data, po + i * 12)
                params = [] if not args else [types[t] for t in struct.unpack_from('<' + 'H' * struct.unpack_from('<I', data, args)[0], data, args + 4)]
                protos.append('(' + ''.join(params) + ')' + types[ret])
            mc, mo = pair(88)
            methods = [struct.unpack_from('<HHI', data, mo + i * 8) for i in range(mc)]
            call_targets = {i for i, (c, p, n) in enumerate(methods)
                            if calls and types[c][1:-1].replace('/', '.') + '#' + strings[n] + protos[p] == calls}
            cc, co = pair(96)
            targets = {i for i, s in enumerate(strings) if needle and needle in s}
            for i in range(cc):
                ci, _, _, _, _, _, cd, _ = struct.unpack_from('<8I', data, co + 32 * i)
                cls = types[ci][1:-1].replace('/', '.')
                if not cd or (class_name and cls != class_name):
                    continue
                if expected_classes is not None and cls not in expected_classes:
                    continue
                counts = []
                for _ in range(4):
                    val, cd = uleb(data, cd)
                    counts.append(val)
                for _ in range(counts[0] + counts[1]):
                    _, cd = uleb(data, cd)
                    _, cd = uleb(data, cd)
                for count in counts[2:]:
                    idx = 0
                    for _ in range(count):
                        diff, cd = uleb(data, cd)
                        idx += diff
                        _, cd = uleb(data, cd)
                        code, cd = uleb(data, cd)
                        _, proto, name = methods[idx]
                        signature = f'{cls}#{strings[name]}{protos[proto]}'
                        if expected and signature in expected:
                            found.add(signature)
                        if class_name or (method and strings[name] + protos[proto] == method):
                            print(filename, signature)
                        if (needle or calls) and code:
                            size = struct.unpack_from('<I', data, code + 12)[0]
                            units = struct.unpack_from('<' + 'H' * size, data, code + 16)
                            for p in range(size - 1):
                                op = units[p] & 255
                                si = units[p + 1]
                                if op == 0x1b and p + 2 < size:
                                    si |= units[p + 2] << 16
                                if op in (0x1a, 0x1b) and si in targets:
                                    print(filename, signature, repr(strings[si]))
                                if op in (0x6e, 0x6f, 0x70, 0x71, 0x72, 0x74, 0x75, 0x76, 0x77, 0x78) and si in call_targets:
                                    print(filename, signature)
    if expected is not None:
        missing = expected - found
        for signature in sorted(missing):
            print('MISSING', signature)
        print(f'Verified {len(found)}/{len(expected)} declared DEX signatures')
        return not missing
    return True


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('apk')
    parser.add_argument('--class', dest='class_name')
    parser.add_argument('--strings')
    parser.add_argument('--calls')
    parser.add_argument('--method')
    parser.add_argument('--verify', help='File of exact class#method descriptors, one per line')
    args = parser.parse_args()
    expected = None if not args.verify else {s.strip() for s in Path(args.verify).read_text(encoding='utf-8').splitlines() if s.strip() and not s.startswith('#')}
    raise SystemExit(0 if scan(args.apk, args.class_name, args.strings, args.calls, args.method, expected) else 1)
