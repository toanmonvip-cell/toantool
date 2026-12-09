# Stage 121 — public RecoveryHost integration candidate

Stage 120 baseline: 25 tests passed on each of Linux, Windows x86 and Windows x64.
Stage 121: 34 tests per platform, including six actual child-process termination points.
Use the public LocalDataRecovery.RecoveryHost facade from the referenced RecoveryComponents assembly.
It holds the same pre-provisioned exclusive dataset lease throughout its lifetime. Do not mix older per-transaction coordinators with new hosts in production; all processes must use the same local file identity, protected against replacement. One host per dataset, not a multi-writer system.

## Required integration contract
1. During controlled deployment, provision the lease and journal once using existing approved procedures. Never recreate missing files at startup. Keep backups and use a protected local directory; network shares, file aliasing and ACLs need separate validation.
2. Reference the net472 DLL. Call RecoveryHost.TryOpen with a factory opening only an existing journal and a trusted startup callback validating dataset identity, integrity, worker quiescence and authoritative state reload. This callback is required even without a pending marker.
3. Call TryStartWorker and acquire TryEnterWork tokens before scheduling. Keep tokens through all effects. BeginStop closes admissions; report WorkerExited only after actual termination and verified cleanup. MarkWorkerUncertain if cleanup is unknown. Worker writes outside Execute are prohibited.
4. Route authorized business mutations through Execute with read-only snapshot, explicit commit/rollback outcome and independent verification/publication. On RecoveryRequired, stop new writes; reconcile only after verified exclusive access and reload. Never replay blindly.
5. TryClose succeeds only when no active workers/tokens or unresolved journal/transaction remain. Keep the host reference until successful close. No unconditional Dispose.

The facade is cooperative, not an ACL or security boundary. It does not supervise/terminate orphaned external processes, validate callback truth, guarantee power-loss durability, or stop direct SQLite access. A process death releases the lease; the successor must independently verify all external workers stopped and reload. The test fixtures are synthetic; do not deploy to customer data until Client call sites, provider version, backups, and integrity checks are reviewed. No Client source or licensing change is included.
