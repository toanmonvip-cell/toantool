"""Find possible original Client backups in user-selected folders, read-only."""
import argparse
import json
import os
import re
import stat
import zipfile
from pathlib import Path

MARK = re.compile(r'appmanager|tiendatvps|qltk|recovery[_ -]?v5[12]', re.I)
EXT = {'.sln', '.csproj', '.vbproj', '.cs', '.dll', '.exe', '.zip', '.bundle', '.db', '.sqlite', '.sqlite3', '.sql', '.bak', '.7z', '.rar'}
SKIP = {'.git', 'node_modules', 'packages', 'obj', '.vs', '__pycache__'}


def linked(path):
    s = path.lstat()
    return stat.S_ISLNK(s.st_mode) or bool(getattr(s, 'st_file_attributes', 0) & 0x400)


def scan(roots):
    matches, errors = [], []
    for root in roots:
        root = Path(root).absolute()
        if not root.is_dir() or linked(root):
            errors.append({'path': str(root), 'error': 'Missing or linked root'})
            continue
        def on_error(exc):
            errors.append({'path': str(exc.filename), 'error': type(exc).__name__})
        for folder, dirs, files in os.walk(root, followlinks=False, onerror=on_error):
            base = Path(folder)
            keep = []
            for name in dirs:
                try:
                    if name.lower() not in SKIP and not linked(base / name):
                        keep.append(name)
                except OSError as exc:
                    on_error(exc)
            dirs[:] = keep
            for name in files:
                p = base / name
                if p.suffix.lower() not in EXT or not MARK.search(str(p)):
                    continue
                try:
                    if linked(p) or not p.is_file():
                        continue
                    row = {'path': str(p), 'bytes': p.stat().st_size, 'kind': p.suffix.lower()}
                    if p.suffix.lower() == '.zip':
                        # Only read central directory; no extraction or nested unpacking.
                        try:
                            with zipfile.ZipFile(p) as z:
                                names = [i.filename for i in z.infolist() if not i.is_dir()]
                                row['project_members'] = [n for n in names if Path(n).suffix.lower() in {'.sln', '.csproj', '.vbproj'}][:100]
                                row['database_members'] = [n for n in names if Path(n).suffix.lower() in {'.db', '.sqlite', '.sqlite3', '.sql'}][:100]
                                row['source_member_count'] = sum(n.lower().endswith('.cs') for n in names)
                        except (OSError, zipfile.BadZipFile, RuntimeError) as exc:
                            row['archive_error'] = type(exc).__name__
                    matches.append(row)
                except OSError as exc:
                    on_error(exc)
    return {'candidates': sorted(matches, key=lambda r: r['path'].lower()), 'errors': errors,
            'note': 'Filename evidence only; no candidate is verified original source. Keep report private.'}


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('roots', nargs='+', help='Explicit backup/source folders to search')
    a = p.parse_args()
    print(json.dumps(scan(a.roots), ensure_ascii=True, indent=2))
