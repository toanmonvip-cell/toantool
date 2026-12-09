# Stage 135 — AppManager integration gate (2026-12-09)

## Rechecked in this stage
- Opened the actual v52 ZIP. SHA256 matches the owner backup manifest; ZIP CRC passes. No source or binaries executed or changed.
- AppManager.sln has three projects; the fourth Tests_Windows project is outside the solution. Release|x86 maps AppManager to Any CPU and does not include Client/Tests build mappings for x86. AppManager.csproj uses net472, WinExe, WinForms, C# 14. Configuration reference and platform discrepancies remain unresolved pending a clean authorized baseline.
- Read README_v52.md and Audit/TEST_REPORT_v52.md directly. They describe previous alterations to protection and confirm no v52 Windows compilation. The owner describes the software as their own; the recovered archive is not independently established as an unmodified authorized baseline. Do not rely on forced success checks or replace another party's licensing protection. Keep original archive immutable.
- Inventoried all seven entries under Dependencies/ with byte lengths and SHA-256 in v52-dependencies.json. SQLite nuspec declares 1.0.118.0. Official package bytes, dependency safety, and distribution rights have not been verified.
- Desktop Commander mrtoan is offline; current runtime has no dotnet, mono or msbuild. No actual compiler errors reproduced this stage.

## Verified reusable components
Independent SDK: Windows x86 7/7 simulated tests; public staging probes 3/3; independent WinForms Acceptance build 0 errors/0 warnings; owner screenshot confirms positive live authorization (Stage 134). No new test run in Stage 135. Saved-key restoration, lock, renewal and reset still pending positive live lifecycle evidence.

## Release gate
Use an authorized baseline without prior forced-success protection modifications, verify dependency provenance and applicable rights, compile in an isolated Windows environment, integrate through legitimate source-level extension points, and validate UI/QLTK/SQLite/worker shutdown and data integrity. Do not upload recovered binaries or source of uncertain provenance to public GitHub. The separate SDK may be integrated into software the owner is authorized to modify, without bypassing existing third-party checks.

No AppManager integration, baseline compilation, regression or final EXE completed. No further server development is necessary for the current gate. Obtain clean source or an authorized integration interface and a working Windows build environment; if neither is recoverable, use an independently implemented client for functionality the owner is entitled to reproduce, not a renamed demo.
