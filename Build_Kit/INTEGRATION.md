# Stage 120 — cooperative local data recovery candidate

- Existing 21 tests passed on Linux and both Windows architectures at Stage 119.
- Stage 120 introduces a required pre-provisioned lease file and four synthetic tests (25 total per platform). CI must pass before adoption.
- Deploy the lease file once in a protected local directory alongside the dataset. Do not delete, rename, replace, or recreate it during normal operation. All participating processes must use the same stable file identity. Do not use on network filesystems without separate validation.
- The lease spans snapshot, journal reservation, business write, verification/publication and marker acknowledgement; recovery holds the same lease. Busy/unavailable lease blocks callbacks. A crashed process releases the OS handle but the durable pending marker must still be reconciled.
- Existing session checks are process-local. Lease on admission is not a lifetime worker lease. External exclusive ownership, worker quiescence, dataset identity and integrity checks remain prerequisites for reconciliation. Noncooperating SQLite writers are not stopped by this mechanism; the negative control remains intentional.
- Client source integration is still blocked. These internal classes may be included as source in the authorized Client assembly or exposed through a reviewed public facade; simply copying the DLL does not integrate them. Preserve the Client's existing licensing, UI and schema.
- Only synthetic fixtures have been used. Do not use on customer databases before integration review, backup/restore and runtime validation.
