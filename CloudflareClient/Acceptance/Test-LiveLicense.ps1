# Independent staging-only acceptance. No AppManager execution.
$ErrorActionPreference = 'Stop'
$base = 'https://tt-staging-toan2026-api.solitary-flower-5827.workers.dev'
if ((Read-Host "Type TEST to create and archive one disposable staging key") -cne 'TEST') { return }
$secret = Read-Host 'ADMIN_TOKEN (not displayed)' -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
try { $token = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr); $secret.Dispose() }
if ($token.Length -lt 32) { $token=$null; throw 'Token must be at least 32 characters' }
$headers = @{Authorization="Bearer $token"}
$label = 'STAGE133 TEST '+[Guid]::NewGuid().ToString('N').Substring(0,12)
$key=$null
$step='health'
$passed=0
$failed=$false
function Post($route,$payload,$auth=$false) {
    $argsMap=@{Uri="$base/$route"; Method='Post'; ContentType='application/json'; Body=($payload|ConvertTo-Json -Compress); MaximumRedirection=0; TimeoutSec=20; ErrorAction='Stop'}
    if($auth){$argsMap.Headers=$headers}
    Invoke-RestMethod @argsMap
}
function Assert($condition) { if (!$condition) { throw 'Unexpected acceptance result' } }
function Denied($route,$payload) {
    $denied=$false
    try { $null=Post $route $payload }
    catch {
        if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 403) { $denied=$true }
        else { throw }
    }
    Assert $denied
}
try {
    $health=Invoke-RestMethod "$base/health" -MaximumRedirection 0 -TimeoutSec 20
    Assert ($health.ok -and $health.service -eq 'tooltoan-api' -and $health.version -eq '3.4.0-rc1')
    Write-Host 'PASS health'; $passed++
    $step='issue'
    $issue=Post 'admin/issue' @{label=$label;amount=1;unit='hour';start_mode='activation';max_devices=1;product_id='tooltoan'} $true
    $key=$issue.key
    Assert ($issue.ok -and $key -match '^TT-[a-f0-9]{64}$')
    Write-Host 'PASS disposable key issued'; $passed++
    $step='activate'
    $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
    try { $bytes=New-Object byte[] 32; $rng.GetBytes($bytes); $aId=[BitConverter]::ToString($bytes).Replace('-','').ToLowerInvariant(); $rng.GetBytes($bytes); $bId=[BitConverter]::ToString($bytes).Replace('-','').ToLowerInvariant() } finally {$rng.Dispose()}
    $a=@{key=$key;device_id=$aId;product_id='tooltoan'}
    $b=@{key=$key;device_id=$bId;product_id='tooltoan'}
    $first=Post 'v1/activate' $a
    Assert ($first.ok -and $first.expires_at -gt $first.server_time)
    Write-Host 'PASS valid activation'; $passed++
    $step='verify and quota'
    $check=Post 'v1/verify' $a
    Assert ($check.ok -and $check.expires_at -eq $first.expires_at)
    Denied 'v1/activate' $b
    Write-Host 'PASS verify and device limit'; $passed++
    $step='lock'
    $r=Post 'admin/lock' @{key=$key} $true
    Assert $r.ok
    Denied 'v1/verify' $a
    Write-Host 'PASS lock'; $passed++
    $step='unlock'
    $r=Post 'admin/unlock' @{key=$key} $true
    Assert $r.ok
    Assert ((Post 'v1/verify' $a).ok)
    Write-Host 'PASS unlock'; $passed++
    $step='renew'
    $r=Post 'admin/renew' @{key=$key;days=1} $true
    Assert $r.ok
    $after=Post 'v1/verify' $a
    Assert ($after.ok -and $after.expires_at -eq ($first.expires_at+86400))
    Write-Host 'PASS renewal +86400 seconds'; $passed++
    $step='reset device'
    $r=Post 'admin/reset-device' @{key=$key;device_id=$aId} $true
    Assert $r.ok
    Denied 'v1/verify' $a
    $next=Post 'v1/activate' $b
    Assert ($next.ok -and $next.expires_at -eq $after.expires_at)
    Write-Host 'PASS device reset'; $passed++
} catch {
    $failed=$true
    $code='n/a'; if($_.Exception.Response){$code=[int]$_.Exception.Response.StatusCode}
    Write-Host "FAIL stage=$step HTTP=$code" -ForegroundColor Red
} finally {
    if ($key) {
        try {
            $r=Post 'admin/delete' @{key=$key} $true
            Assert $r.ok
            Write-Host 'PASS test license archived'
        } catch {
            $failed=$true
            Write-Host "CLEANUP FAILED: archive test label $label manually in Admin" -ForegroundColor Red
        }
    } else {
        Write-Host "If issuance was interrupted, check Admin for test label $label."
    }
    $key=$null; $token=$null; $headers=$null; $issue=$null; $a=$null; $b=$null
}
if($failed){Write-Host "RESULT incomplete ($passed/8)" -ForegroundColor Red; exit 1}
Write-Host "RESULT $passed/8 live checks passed; test license archived" -ForegroundColor Green
