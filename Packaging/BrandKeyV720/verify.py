"""Check the private V7.20 Brand Key input before working on trade revival."""
import argparse
import hashlib
import io
import json
from pathlib import Path
from zipfile import ZipFile

DIGEST = '726f2e9c0f5ae03c07e919b0c752a535b92f6d6bd77afa30b5fdcdf0d49f224e'
CLIENT = 'Tool Xiang/'
TARGETS = {
    'core': ['local/compat/LoginCodec', 'local/compat/BossK2'],
    'mod-auto-dibuon': ['mod/ModAutoTrade', 'mod/ModAutoTradeV3'],
    'mod-auto-farm': ['mod/ModAutoFarm'],
}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def check_crc(archive):
    bad = archive.testzip()
    require(bad is None, f'Bad CRC for {bad}')


def verify(data, extracted=None):
    require(len(data) == 48351044, 'Unexpected length')
    require(digest(data) == DIGEST, 'Wrong baseline or part order')
    with ZipFile(io.BytesIO(data)) as package:
        check_crc(package)
        names = package.namelist()
        require(len(names) == len(set(names)) == 204, 'Unexpected file list')
        require(sum(n.startswith(CLIENT) for n in names) == 196, 'Client layout')
        manifest = json.loads(package.read('PACKAGE_SHA256.json'))
        require(set(manifest) == set(names) - {'PACKAGE_SHA256.json'}, 'Manifest coverage')
        for name in names:
            content = package.read(name)
            if name in manifest:
                require(digest(content) == manifest[name], name)
            if extracted is not None:
                require(content == (extracted / name).read_bytes(), 'Changed: ' + name)
        with ZipFile(io.BytesIO(package.read(CLIENT + 'Launcher.jar'))) as launcher:
            check_crc(launcher)
        classes = {}
        with ZipFile(io.BytesIO(package.read(CLIENT + 'Runtime.dat'))) as runtime:
            check_crc(runtime)
            jars = [x for x in runtime.namelist() if x.endswith('.jar')]
            require(len(jars) == 14, 'Unexpected runtime layout')
            for name in jars:
                with ZipFile(io.BytesIO(runtime.read(name))) as jar:
                    check_crc(jar)
                    for target in TARGETS.get(Path(name).stem, []):
                        code = jar.read(target + '.class')
                        require(code[:4] == bytes.fromhex('cafebabe'), target)
                        version = int.from_bytes(code[6:8], 'big')
                        require(version == 52, 'Unexpected class version: ' + target)
                        classes[target] = dict(major=version, sha256=digest(code))
        require(set(classes) == {c for group in TARGETS.values() for c in group}, 'Missing trade dependencies')
        return dict(sha256=DIGEST, files=len(names), manifest=len(manifest),
                    jars=len(jars), extracted_checked=extracted is not None,
                    classes=classes)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive', type=Path)
    parser.add_argument('--extracted', type=Path)
    args = parser.parse_args()
    print(json.dumps(verify(args.archive.read_bytes(), args.extracted), indent=2))
