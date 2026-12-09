# Stage 124 — schema discovery and synthetic integrity tests

Original QLTK F01–F11 names and types remain unknown. No changes to the C# adapter or original Client. Use the Python 3.13 tool only with an authorized consistent offline SQLite copy. Do not upload databases or reports to the public repository.

Run: python schema_audit.py PATH_TO_OFFLINE_COPY

The report contains object names, declared types, nullability, PK positions, hidden/generated columns, index details and foreign keys, and integrity/foreign-key-check status. It does not export row values, raw DDL, trigger bodies, CHECK expressions or default literals. Declared SQLite types are not proof of actual storage classes. Complete DDL, dependencies, mapping and identity still need private review. Unsupported schemas may fail closed. Read-only mode does not guarantee absence of sidecar file activity on WAL databases.

Run synthetic tests: python -m unittest -v test_schema_audit

Seven cases include read-only inspection, constraints, FK violations, full SQLite backup API restore into separate new files with committed WAL content, NULL vs empty vs BLOB, corruption/missing files, and generated columns. Not a production backup utility. Physical disk failures, cross-database atomic backup of business DB plus journal, original provider compatibility, and power-loss durability are untested.
