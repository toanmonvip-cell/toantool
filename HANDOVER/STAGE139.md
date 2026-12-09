# Stage 139 — Windows toolchain preflight (2026-12-09)

- Desktop Commander mrtoan online; PowerShell commands executed successfully.
- Windows Downloads contains AppManager recovery v49/v50/v51/v52. The local v52 archive SHA256 DA0536C8B2E78D1BFC7B37EEA54D31E34654379D58EBFE1422777B689E7E77B3 matches the recorded backup. No recovered AppManager code or binary executed or modified.
- System SDK 8.0.425. Git unavailable in PATH, installed net472 reference assemblies absent. PowerShell Restricted policy remains unchanged.
- Built a new independent net472 x86 WinForms probe using SDK 8 and Microsoft.NETFramework.ReferenceAssemblies 1.0.3 from NuGet. Build succeeded: 0 errors, 0 warnings, 3.63 seconds. Form construction PASS, process exit 0. Local path ToolToan-BuildTools/net472-preflight, build.log retained. This is a toolchain check, not AppManager.
- Microsoft official .NET 10 install script signature validated, but PowerShell policy blocked its execution. No policy change. Started obtaining the official portable SDK 10.0.405 release ZIP via Microsoft release metadata for SHA512 and executable signature verification; download not yet verified or extracted at last check. System .NET 8 untouched.
- Stage 137 SQLite fingerprint/compatibility and Stage 134 independent live license evidence still valid. Original v52 contains documented prior protection modifications; need clean authorized source or supported integration interface. Baseline build, actual Client integration, UI/QLTK/worker/Launcher regression and final EXE remain incomplete.
