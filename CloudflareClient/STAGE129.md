# Stage 129 — Windows build and live acceptance checkpoint

Verified run 48339620500 (commit 4c144c1feafc4f2dc645d91d4c86a8df858efe79): Windows x86 net472 build succeeded with 0 errors and 0 warnings; all 7 isolated SDK tests passed. Artifact 16301643447. Those tests simulate API outcomes.

The new LiveProbe project exercises the public staging health route, unauthenticated admin denial, and malformed key denial via the compiled C# transport. It cannot issue, activate, renew, lock or revoke a real license. The workflow contains the public staging origin only, no credentials. It runs once per matching push, not periodically. Its status must be checked independently.

Original AppManager source remains unavailable; current archives contain compiled executables and runtime assets rather than the original C# project. The Windows device is offline. Recovery SDK and main are unchanged. Do not release a transport DLL or probe as TOOLTOAN_CLOUDFLARE_EDITION.exe. Positive live tests require a disposable authorized key and an isolated host. Original Client integration and regression remain blocked.
