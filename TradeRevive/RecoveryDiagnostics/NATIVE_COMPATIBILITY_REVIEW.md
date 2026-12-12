# Native compatibility review (offline; not a release)

Baseline: TOAN_V7.20_BRAND_KEY_TEST.zip, SHA-256 726f2e9c0f5ae03c07e919b0c752a535b92f6d6bd77afa30b5fdcdf0d49f224e. 204 ZIP entries, CRC valid, 203 manifest checks passed.

Recovered diagnostic class copies restored to the original namespace: ModAutoTrade 28 constant-pool UTF8 edits, ModAutoTradeV3 26, ModAutoFarm 53. Original FarmPhase and synthetic enum switch helper retained byte-for-byte. Major version 52 for all three recovered copies. javap declarations and descriptors match original: 194/194, 258/258, 433/433, 15/15 enum, 2/2 helper. Class.forName with initialize=false and reflection on declared members pass under Java 21 -Xverify:all. No game execution, class initialization, replacement JAR or installation.

Relevant tick/death-handler methods have matching symbolic invocation sequences (52, 65, 13 calls). Opcode sequences differ; this is not evidence of behavioral equivalence. Legacy item-revival has a timer; V3 invokes TradeSupport.beforeTick before death handling; the Farm handler has item checks, retries and fallback. These behaviors cannot simply be reused for gem transactions without verifying payment and response semantics.

10 further C# type exports; 129 top-level paths remain missing. Full project build, live WinForms registration, spendable gem balance, revival transaction, escort continuity, Windows login and Java 8 runtime acceptance remain unverified. No modification to Runtime.dat, original Client, licensing, networking, Proxy or SQLite. No V7.21 release.

Private review package: TOOLTOAN_V720_NATIVE_COMPATIBILITY_REVIEW.zip, 44 files, CRC valid, SHA-256 0342b95ba279f0f58a930ec7ca96182daa4869bd21868d442cf461a836b509b0. Includes diagnostics, logs and additional recovered C# exports, not a runnable build. Proprietary recovered code and binaries are not uploaded to the public repository.
