"""Synthetic fixtures only. Backup and restore are tested to new files."""
import hashlib
import sqlite3
import tempfile
import unittest
from contextlib import closing
from pathlib import Path
from schema_audit import audit


class SchemaTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.source = self.root / 'synthetic.db'
        self.db = sqlite3.connect(self.source)
        self.addCleanup(self.db.close)
        self.db.executescript('''
            PRAGMA foreign_keys=ON;
            CREATE TABLE parent(id INTEGER PRIMARY KEY);
            INSERT INTO parent VALUES(1);
            CREATE TABLE sample(id TEXT NOT NULL PRIMARY KEY COLLATE BINARY,
                f01 TEXT, f02 INTEGER CHECK(f02 >= 0), f03 REAL, f04 BLOB,
                f05 TEXT UNIQUE, f06 TEXT, f07 TEXT, f08 TEXT, f09 TEXT,
                f10 TEXT, f11 INTEGER REFERENCES parent(id));
            CREATE TABLE events(id TEXT);
            CREATE TRIGGER sample_insert AFTER INSERT ON sample
            BEGIN INSERT INTO events VALUES(new.id); END;
            CREATE INDEX sample_f02 ON sample(f02);
        ''')
        self.values = ('row', 'Tiếng Việt', 9223372036854775807, 1.25,
                       b'\x00\xff\x10', 'unique', None, '', '  space  ', 'quote\'', 'x', 1)
        self.db.execute('INSERT INTO sample VALUES(?,?,?,?,?,?,?,?,?,?,?,?)', self.values)
        self.db.commit()

    def test_readonly_schema_and_no_values(self):
        before = hashlib.sha256(self.source.read_bytes()).hexdigest()
        report = audit(self.source)
        self.assertEqual(before, hashlib.sha256(self.source.read_bytes()).hexdigest())
        self.assertTrue(report['integrity_ok'])
        self.assertEqual(report['foreign_key_violation_count'], 0)
        t = next(t for t in report['tables'] if t['name'] == 'sample')
        self.assertEqual(len(t['columns']), 12)
        self.assertEqual([c['type'] for c in t['columns'][1:5]], ['TEXT','INTEGER','REAL','BLOB'])
        self.assertEqual(t['foreign_keys'][0]['table'], 'parent')
        self.assertTrue(any(o['type']=='trigger' for o in report['objects']))
        self.assertTrue(any(i['name']=='sample_f02' for i in t['indexes']))
        self.assertNotIn('Tiếng Việt', str(report))

    def test_constraints_reject_invalid_changes(self):
        for sql in ("UPDATE sample SET f02=-1", "UPDATE sample SET f11=99",
                    "INSERT INTO sample(id,f05) VALUES('other','unique')",
                    "INSERT INTO sample(id) VALUES(NULL)"):
            with self.assertRaises(sqlite3.IntegrityError):
                self.db.execute(sql)
            self.db.rollback()
        self.assertEqual(self.db.execute('SELECT * FROM sample').fetchone(), self.values)

    def test_foreign_key_violation_detected(self):
        self.db.execute('PRAGMA foreign_keys=OFF')
        self.db.execute('UPDATE sample SET f11=99')
        self.db.commit()
        self.assertEqual(audit(self.source)['foreign_key_violation_count'], 1)

    def test_backup_restore_full_database_with_wal(self):
        self.assertEqual(self.db.execute('PRAGMA journal_mode=WAL').fetchone()[0], 'wal')
        self.db.execute('UPDATE sample SET f06=?', ('WAL committed',))
        self.db.commit()
        expected = self.db.execute('SELECT * FROM sample').fetchall()
        original_schema = list(self.db.execute('SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name'))
        backup = self.root / 'backup.db'
        restored = self.root / 'restored.db'
        with closing(sqlite3.connect(backup)) as dst:
            self.db.backup(dst)
        self.db.execute('DELETE FROM sample')
        self.db.commit()
        with closing(sqlite3.connect(backup.as_uri()+'?mode=ro', uri=True)) as src:
            with closing(sqlite3.connect(restored)) as dst:
                src.backup(dst)
        with closing(sqlite3.connect(restored)) as dst:
            self.assertEqual(dst.execute('SELECT * FROM sample').fetchall(), expected)
            self.assertEqual(dst.execute('SELECT * FROM events').fetchall(), [('row',)])
            self.assertEqual(dst.execute('SELECT * FROM parent').fetchall(), [(1,)])
            self.assertEqual(list(dst.execute('SELECT type,name,tbl_name,sql FROM sqlite_master ORDER BY type,name')), original_schema)
            self.assertEqual(dst.execute('SELECT typeof(f01),typeof(f02),typeof(f03),typeof(f04),typeof(f06),typeof(f07) FROM sample').fetchone(), ('text','integer','real','blob','text','text'))
        self.assertTrue(audit(restored)['integrity_ok'])
        self.assertEqual(audit(restored)['foreign_key_violation_count'], 0)
        self.assertEqual(self.db.execute('SELECT count(*) FROM sample').fetchone()[0], 0)

    def test_null_empty_and_blob_distinct(self):
        self.assertEqual(self.db.execute('SELECT typeof(f06),typeof(f07),length(f07),hex(f04) FROM sample').fetchone(), ('null','text',0,'00FF10'))

    def test_corrupt_and_missing_rejected(self):
        bad = self.root / 'bad.db'
        bad.write_bytes(b'not sqlite')
        with self.assertRaises(sqlite3.DatabaseError):
            audit(bad)
        missing = self.root / 'missing.db'
        with self.assertRaises(FileNotFoundError):
            audit(missing)
        self.assertFalse(missing.exists())

    def test_generated_column_reported(self):
        self.db.execute('CREATE TABLE derived(x INTEGER, y INTEGER GENERATED ALWAYS AS (x+1) STORED)')
        self.db.commit()
        t = next(t for t in audit(self.source)['tables'] if t['name']=='derived')
        self.assertEqual(t['columns'][1]['hidden'], 3)


if __name__ == '__main__':
    unittest.main(verbosity=2)
