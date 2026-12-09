"""Local, read-only SQLite schema inspection; never exports record values."""
import argparse
import json
import sqlite3
from pathlib import Path
from contextlib import closing


def audit(path):
    uri = Path(path).resolve(strict=True).as_uri() + '?mode=ro'
    with closing(sqlite3.connect(uri, uri=True)) as db:
        db.row_factory = sqlite3.Row
        db.execute('PRAGMA query_only=ON')
        db.execute('PRAGMA trusted_schema=OFF')
        db.execute('BEGIN')
        objects = [dict(r) for r in db.execute(
            "SELECT type,name,tbl_name FROM sqlite_master ORDER BY type,name")]
        tables = []
        for obj in objects:
            if obj['type'] != 'table' or obj['name'].startswith('sqlite_'):
                continue
            name = obj['name']
            columns = [dict(r) for r in db.execute(
                'SELECT cid,name,type,"notnull",pk,hidden, '
                'dflt_value IS NOT NULL AS has_default FROM pragma_table_xinfo(?)', (name,))]
            fks = [dict(r) for r in db.execute('SELECT * FROM pragma_foreign_key_list(?)', (name,))]
            indexes = []
            for idx in db.execute('SELECT * FROM pragma_index_list(?)', (name,)):
                item = dict(idx)
                item['columns'] = [dict(r) for r in db.execute('SELECT * FROM pragma_index_xinfo(?)', (idx['name'],))]
                indexes.append(item)
            tables.append({'name': name, 'columns': columns, 'foreign_keys': fks, 'indexes': indexes})
        integrity = [r[0] for r in db.execute('PRAGMA integrity_check')]
        fk_count = sum(1 for _ in db.execute('PRAGMA foreign_key_check'))
        return {'sqlite_version': sqlite3.sqlite_version, 'objects': objects, 'tables': tables,
                'integrity_ok': integrity == ['ok'], 'foreign_key_violation_count': fk_count}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('database', help='Offline copy of an authorized SQLite database')
    args = parser.parse_args()
    result = audit(args.database)
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0 if result['integrity_ok'] and result['foreign_key_violation_count'] == 0 else 1


if __name__ == '__main__':
    raise SystemExit(main())
