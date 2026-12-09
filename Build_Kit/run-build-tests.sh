#!/usr/bin/env bash
# Linux or WSL with .NET 10 SDK and libsqlite3. Test fixtures are synthetic.
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
mkdir -p "$root/Logs"
log="$root/Logs/dotnet-tests-$(date -u +%Y%m%dT%H%M%SZ)-$$.log"
exec > >(tee "$log") 2>&1
fail() { printf '%s\n' "$1"; exit "$2"; }
command -v dotnet >/dev/null || fail 'BLOCKED: dotnet CLI not found. Install .NET 10 SDK.' 10
[[ "$(uname -s)" == Linux ]] || fail 'BLOCKED: Linux or WSL required by this test adapter.' 11
dotnet --info
sdk="$(dotnet --version)"
[[ "$sdk" == 10.* ]] || fail "BLOCKED: selected SDK $sdk is not .NET 10." 12
cd "$root/Source"
dotnet restore CoordinatorTests.csproj --ignore-failed-sources || fail 'BUILD FAILED: restore' 20
dotnet build CoordinatorTests.csproj -c Release --no-restore || fail 'BUILD FAILED: compilation' 21
out="$root/Logs/test-output-$(date -u +%Y%m%dT%H%M%SZ)-$$.txt"
set +e
dotnet bin/Release/net10.0/CoordinatorTests.dll | tee "$out"
status=("${PIPESTATUS[@]}")
set -e
[[ "${status[0]}" == 0 && "${status[1]}" == 0 ]] || fail 'TEST FAILED: nonzero test process or log status' 30
pass_count=$(grep -c '^PASS ' "$out" || true)
fail_count=$(grep -c '^FAIL ' "$out" || true)
[[ "$pass_count" == 21 && "$fail_count" == 0 ]] || fail "TEST FAILED: expected 21 PASS, got $pass_count PASS / $fail_count FAIL" 31
grep -Fxq 'RESULT 21 passed, 0 failed' "$out" || fail 'TEST FAILED: result summary missing' 32
printf '%s\n' 'PASS: compiled .NET 10 test harness; 21/21 synthetic tests passed.' 'Not a Client build or Windows runtime verification.'
