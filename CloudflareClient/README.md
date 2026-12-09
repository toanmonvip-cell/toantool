# Stage 128 — Cloudflare transport candidate

This directory contains the HTTPS activation/verification transport from the independent ToolToan RC1 client SDK, isolated as a net472 x86 library. It does not include or modify AppManager, RecoveryComponents, the original licensing mechanism, or any business data. The existing Recovery SDK remains unchanged.

Build: `dotnet build CloudflareClient/ToolToan.Transport.csproj -c Release` on Windows with the .NET Framework 4.7.2 reference assemblies.

The endpoint is supplied by the authorized application at construction. No production URL, admin token, customer key, device identity or database is embedded here. Only use an HTTPS origin under your control. API requests use POST /v1/activate and POST /v1/verify with key, device_id and product_id. HTTP 400/403 are denial outcomes; other errors fail closed at the application layer. The caller must independently enforce authorization, expiry, safe shutdown and session cancellation; the transport alone is not a complete licensing system.

The separate RC1 delivery includes DPAPI storage and session handling. Those files are not part of this transport-only checkpoint. Original AppManager project and actual integration call sites remain unavailable. Do not label this DLL an AppManager release or use it to bypass an existing authorization mechanism.
