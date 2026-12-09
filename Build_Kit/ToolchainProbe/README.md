# Independent local toolchain probe
Copy this directory outside the repository if using SDK 8 because repository global.json requires SDK 10. Build with `dotnet build -c Release --source https://api.nuget.org/v3/index.json`. Run the generated EXE on Windows; it must exit 0. Does not load AppManager or change licensing.
