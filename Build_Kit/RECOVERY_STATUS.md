# Stage 125 — recovery checkpoint (2026-12-09)

Status: original Client integration blocked; preserve existing code. This checkpoint is documentation, not a new binary or implementation.

## Verified baseline
- Stage 123 commit b59496cdf43658ba1542f7125b3ead0b9bbb3e2d: 34 synthetic recovery scenarios on Linux x64 and Windows x86/x64, plus 14 independent SDK scenarios on each Windows architecture (130 successful executions).
- Stage 124 commit 51eecb8d683b440b20a49c908395092246f39793: 7 synthetic schema-audit tests on Windows and Linux CI, plus 7 local executions reported in Stage 124. CI run 48279434182 passed both jobs.
- Stage 124 recovery regression CI run 48279434176 also passed 34 scenarios, compiled the net472 library with zero warnings and errors. These runs are not end-to-end Client acceptance.

## Discovery status
Available recovery archive and Git bundle contain the partial recovery components and separate QLTK Local Companion, not the full original Client project. The accessible repository main branch contains the recovery SDK and schema audit tools. No new original business source or database schema was recovered in this checkpoint.

## Integration gates
1. Obtain authorized original Client source/project or a legitimately recoverable business assembly; preserve original files.
2. Obtain an approved offline schema-only database copy or official DDL and verify actual F01–F11 mapping, storage types, constraints, dependencies and identity semantics. Do not publish customer records or private originals to this public repository.
3. Review original QLTK read/write and Launcher/Auto worker call sites before applying the SDK. Validate actual provider and runtime compatibility.
4. Run end-to-end acceptance against isolated, sanitized fixtures; verify backup/restore and clean shutdown.
5. Only publish an AppManager Free Edition executable after authorized source-level integration and release acceptance. Current DLLs are recovery SDK candidates, not Client replacements.

No original executable, licensing, database schema or business source changed at this checkpoint. No duplicate archive produced.
