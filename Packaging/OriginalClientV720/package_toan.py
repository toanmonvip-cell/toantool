import hashlib, json, sys, zipfile
from pathlib import Path, PurePosixPath

original, launcher, logo, output = map(Path, sys.argv[1:5])
sha = lambda data: hashlib.sha256(data).hexdigest()
expected = 'b9ffcfec6cba556759dc89e6b9ac564847f8b302024b3452344fa0d726494d06'
assert sha(original.read_bytes()) == expected, 'Unexpected original ZIP'
assert sha(launcher.read_bytes()) == 'd61f5933455960db4d520070abd97fce395e173cd7f38f6ee3001e6178fdaa97', 'Unexpected launcher artifact'
assert sha(logo.read_bytes()) == '92748dc6acef538b664a29fb1c57a9f485a5de667e39fd09d8d27b5619bbd516', 'Unexpected logo'
assert not output.exists(), 'Output already exists'
files = {}
with zipfile.ZipFile(original) as z:
    assert z.testzip() is None
    for item in z.infolist():
        if item.is_dir():
            continue
        parts = PurePosixPath(item.filename).parts
        assert parts[0] == 'Tool Xiang' and len(parts) > 1 and '..' not in parts and '\\' not in item.filename
        name = 'Client/' + '/'.join(parts[1:])
        assert name not in files
        files[name] = z.read(item)
assert len(files) == 196
with zipfile.ZipFile(launcher) as z:
    assert z.testzip() is None
    for name in ('TOOLTOAN.exe', 'TOOLTOAN.exe.config', 'ToolToan.Transport.dll'):
        files[name] = z.read(name)
files['TOAN_BRAND.png'] = logo.read_bytes()
files['HUONG_DAN_TOAN.txt'] = '''TOOLTOAN V7.20 - ORIGINAL CLIENT EDITION
Giai nen day du, mo TOOLTOAN.exe, xac thuc key Cloudflare.
Client goc duoc giu nguyen 196 tep. Khong kem script Firewall, khong doi Runtime.dat, khong tich hop V7.21.
Quy tac mang da ton tai tren Windows khong bi thay doi boi goi nay.
Launcher doi tieu de va icon Farm neu tim thay dung cua so cua tien trinh da mo. Chay EXE goc truc tiep co the bo qua launcher.
Chua kiem thu game, key that va Proxy tren VPS. Khong xac nhan Client an toan; chi thu trong moi truong cach ly voi tai khoan thu.
'''.encode('utf-8-sig')
manifest = {name: sha(data) for name, data in sorted(files.items())}
with zipfile.ZipFile(output, 'x', compression=zipfile.ZIP_DEFLATED, compresslevel=6) as z:
    for name, data in sorted(files.items()):
        z.writestr(name, data)
    z.writestr('PACKAGE_SHA256.json', json.dumps(manifest, indent=2))
with zipfile.ZipFile(output) as z:
    assert z.testzip() is None
    assert len(z.namelist()) == len(manifest) + 1
    assert all(sha(z.read(name)) == digest for name, digest in manifest.items())
print(f'PASS {len(manifest)} hashes; 196 unchanged client files; {output.stat().st_size} bytes; ZIP SHA256 {sha(output.read_bytes())}')
