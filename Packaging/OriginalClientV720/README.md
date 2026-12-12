# TOOLTOAN V7.20 — Original Client Edition

Restore the exact original Client baseline, retaining the separately built TOAN startup key gate and cosmetic Farm branding. No V7.21 experimental classes, network containment scripts, firewall changes, or modifications to third-party client bytes are included. Existing OS firewall policies remain untouched.

## Packaging
Use Python 3 (without -O) and the exact locally held input files:

    python package_toan.py "Tool Xiang - Full v7.20(3).zip" TOAN-FARM-BRANDING-x86.zip TOAN_BRAND.png TOOLTOAN_V7.20_ORIGINAL_CLIENT.zip

The launcher artifact is from the successful Windows CI run https://github.com/toanmonvip-cell/toantool/actions/runs/48807158877 (artifact 16533783378). Its source is commit a100e314551b3bb3d0d9fbfc7002ff993a56867a. The original archive and personal logo are intentionally not published in this public repository; use authorized local copies. The packaging script verifies the three input SHA-256 values and all output entries, with 196 original client files and 201 manifest hashes.

## Verification limits
The earlier Windows CI verified x86 build, simulated license-gate cases and a disposable cross-process title/icon probe. It did not verify the actual Farm window, real key activation, game login, Proxy, or security of the original client. The startup wrapper does not prevent direct execution of the original EXE. Use an isolated test environment with synthetic accounts. Existing operating system rules are not modified. No original third-party executable, account data, or secret is published by this packaging commit.
