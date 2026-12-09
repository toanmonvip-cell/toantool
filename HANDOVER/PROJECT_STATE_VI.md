# Latest checkpoint: Stage 135

Read [STAGE135.md](STAGE135.md) and [STAGE134.md](STAGE134.md) first. The material below is the historical Stage 130.1 handover; later checkpoints supersede its status. No final EXE has been produced.

# TOOLTOAN — bàn giao dự án Stage 130.1 (2026-12-09)

## Mục tiêu
Phục hồi AppManager WinForms .NET Framework 4.7.2, x86, giữ nguyên UI, QLTK F01–F11, SQLite, Launcher.jar, Java Runtime, worker và nghiệp vụ. Tích hợp hệ thống giấy phép riêng của chủ sở hữu vào project được phép chỉnh sửa. Đích bàn giao TOOLTOAN_CLOUDFLARE_EDITION.exe, không phải launcher/demo đổi tên. Không thêm bán hàng/thanh toán.

## Đọc tiếp từ đây
- Recovery SDK: Build_Kit/ (Stage 125/126), giữ nguyên.
- Cloudflare Licensing SDK: CloudflareClient/ (Stage 128/129), lưu DPAPI CurrentUser, ID cài đặt, xác thực định kỳ, fail closed. ID cài đặt không phải HWID bất biến.
- Server đã triển khai 3.4.0-rc1: https://tt-staging-toan2026-api.solitary-flower-5827.workers.dev/health
- Admin: https://tt-staging-toan2026-api.solitary-flower-5827.workers.dev/admin
- API: POST /v1/activate và /v1/verify, JSON key/device_id/product_id, product mặc định tooltoan. Không nhúng ADMIN_TOKEN vào Client.
- Workers + D1; R2 chưa kích hoạt. Không tạo lại database/server hiện có. Secret ADMIN_TOKEN đã được đặt qua Wrangler và Admin đã đăng nhập thành công. Không có secret trong tài liệu này.
- Gói mã nguồn Server RC1 và Client Demo nằm trong bản sao lưu riêng của chủ dự án, chưa được đưa toàn bộ lên GitHub.

## Kiểm thử đã xác minh trực tiếp
- Run 48339620500 / commit 4c144c1feafc4f2dc645d91d4c86a8df858efe79: SDK Windows x86, 0 errors, 0 warnings, 7/7 test mô phỏng đạt. Artifact 16301643447.
- Run 48340350771 / commit 219c1f75737958a725e700232ad2aaa91312718a: SDK regression success, artifact 16301344057.
- Run 48340351179: LiveProbe success, 0 errors, 3 CS0649 warnings trong DTO Health. PE32 x86 managed DLL xác minh. Health thật, admin không token trả 401, C# SDK gửi key sai định dạng bị từ chối: 3/3 PASS.
- DLL trong LiveProbe: SHA256 36143D0E1791444F669E9921AB7C776B0F467DA73B8D967D56C9F0AEFECF3F4B.
- Kiểm thử dương với key thật và toàn bộ vòng đời key chưa nghiệm thu đầy đủ. Không đánh đồng với test Client gốc.

## Project C# phục hồi tìm thấy ngày 2026-12-09
Chủ dự án tải lên v51, v52 và toantool-main.zip. Đọc trực tiếp ZIP:
- v51: 370 file, 103119448 byte giải nén.
- v52: 387 file, 109309214 byte giải nén, 31 file .cs tổng 23989165 byte, 4 .csproj và 1 .sln. Có AppManager.sln, AppManager_298/AppManager.csproj (WinExe, WinForms, net472, LangVersion 14), Licensing/Client/Client.csproj, Licensing/Tests/Tests.csproj, Tests_Windows/Tests_Windows.csproj.
- v52 chứa 370 đường dẫn của v51, thêm 17 file và thay đổi nội dung 2 file chung. Có SQLite.Interop.dll x86/x64 và báo cáo thử nghiệm.
- README_v52.md và Audit/TEST_REPORT_v52.md nói rõ v52 chưa biên dịch trên Windows. Các kết quả test cũ trong archive chỉ là báo cáo nguồn, không được kiểm chứng lại trong Stage 130.1.
- v52 là ứng viên phục hồi, không phải mã nguồn nguyên bản xác minh 100%. Bản gốc ZIP giữ bất biến.
- Kho Public: không công bố nguyên ZIP phục hồi, mã dịch ngược chưa rà soát quyền phân phối, tài nguyên nhị phân, cấu hình bí mật, cơ sở dữ liệu người dùng hoặc khóa. Bản sao lưu riêng chứa các archive gốc và mã nguồn RC1; manifest SHA-256 nằm tại HANDOVER/archive-manifest.json.

## Nhiệm vụ tiếp theo — Stage 131
1. Lấy v52 từ bản sao lưu riêng, đối chiếu SHA-256 và lưu bản gốc chỉ đọc; rà soát quyền sử dụng, tài nguyên, dependency, thông tin nhạy cảm và tính hợp lệ của cơ chế cấp phép.
2. Build baseline v52 trong Windows cô lập, chưa thay đổi cơ chế bảo vệ hiện có. Ghi log thực tế, xác minh PE32 x86, dependency SQLite native, Java, tài nguyên nhúng.
3. Đối chiếu các điểm khởi động và nghiệp vụ từ mã nguồn được phép sửa. Tích hợp API bản quyền riêng qua đường tích hợp được phép, không vô hiệu hóa hay né tránh cơ chế bảo vệ của bên khác.
4. Kiểm thử bằng key thử hợp lệ, khóa/gia hạn/reset, hết hạn, mất mạng, shutdown worker an toàn, backup/restore SQLite, QLTK F01–F11 và hồi quy GUI. R2 không thuộc phạm vi hiện tại.
5. Chỉ phát hành TOOLTOAN_CLOUDFLARE_EDITION.exe khi build và nghiệm thu toàn bộ Client thật. Kèm source, dependency hợp lệ, log, hash và hướng dẫn rebuild.

## Giới hạn
Chưa biên dịch v52, chưa thay đổi Client AppManager gốc, chưa tích hợp Cloudflare vào AppManager, chưa xuất EXE cuối. SDK và LiveProbe là sản phẩm độc lập. Máy mrtoan không phản hồi ở lần kiểm tra gần nhất. GitHub công khai không phải bản sao lưu đầy đủ của các archive riêng. Giữ bản sao lưu ngoài GitHub.
