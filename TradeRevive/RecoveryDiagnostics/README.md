# Auto Escort Core Build — diagnostic checkpoint

Private inputs: TOOLTOAN_V720_ESCORT_BUILD_RECOVERY.zip SHA-256 3fb54aabba2ceb89cd0b94618d9a4246c55349140a04f83008f3b76159c2788c and TOAN_V7.20_BRAND_KEY_TEST.zip SHA-256 726f2e9c0f5ae03c07e919b0c752a535b92f6d6bd77afa30b5fdcdf0d49f224e (204 entries, CRC passed).

Actual local JDK 21.0.12.1 javac --release 8 results:

| Class | Initial errors | After namespace alias | After source repairs | Matching normalized outer-class member signatures |
|---|---:|---:|---:|---:|
| ModAutoTrade | 126 | 0 | 0 | 194/194 |
| ModAutoTradeV3 | 158 | 1 | 0 | 258/258 |
| ModAutoFarm | 541 | 15 | 0 | 433/433 |

The classpath alias is deliberately compile-only and strips resources. Repaired V3 boolean return based on original (II)Z descriptor and branch; repaired Farm null overload, reused local variable types and explicit casts; reconstructed diagnostic enum with original names and field aliases. All four diagnostic class outputs have major version 52. FarmPhase has 13 matching, 2 missing and 13 extra members (15 original / 26 rebuilt). Outer signature match after namespace normalization is not behavior equivalence. Do NOT execute or install any diagnostic classes or alias JARs.

The separately delivered private ZIP TOOLTOAN_V720_AUTO_ESCORT_CORE_DIAGNOSTIC.zip has 18 entries, CRC passed, SHA-256 124ead8f319356ecf2c43a97e56e809fc2815e251a11697723db68980943bb2e. It contains the private repaired diagnostic sources, scripts and compiler logs. No proprietary recovered source or binaries are uploaded here.

No modification to the original Client, Runtime.dat, licensing, network, or transaction logic. No live game execution, C# build or V7.21 release. Further work requires compatible enum/member restoration, behavioral verification, and authorized live integration with verified revival and escort semantics. Do not substitute server source with different payment currency.
