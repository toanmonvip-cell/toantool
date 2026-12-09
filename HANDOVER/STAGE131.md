# Stage 131 — kiểm tra baseline v52 (2026-12-09)

Nguồn: AppManager_CSharp_Recovery_v52(2).zip, SHA-256 da0536c8b2e78d1bfc7b37eea54d31e34654379d58ebfe1422777b689e7e77b3. CRC toàn ZIP đạt; 387 tệp, không có đường dẫn trùng hoặc thoát thư mục. Không thực thi EXE, DLL, Java hay script trong archive.

## Kết quả tĩnh
- AppManager.sln có 3 project: AppManager, Client, Tests. Tests_Windows là project thứ tư ngoài solution.
- AppManager_298/AppManager.csproj: WinExe, WinForms, net472, C# 14, AllowUnsafeBlocks. Không khai báo PlatformTarget x86. Solution Release|x86 ánh xạ AppManager sang Release|Any CPU. Cần xác minh PE và bitness sau build.
- ApplicationConfig Include="AppManager.exe.config" không tồn tại; archive có AppManager_298/app.config. Đây là sai lệch đường dẫn, chưa phải lỗi compiler đã tái hiện.
- 3 tài nguyên nhúng Offline.Literals, Launcher.jar, Runtime.dat và app.ico đều tồn tại.
- 4 DLL chính có mặt: AppManager.Licensing.dll (13824 byte), System.Data.SQLite.dll (431792 byte), x86/SQLite.Interop.dll (1447600 byte, machine 0x14c), x64/SQLite.Interop.dll (1829040 byte, machine 0x8664). Chưa xác nhận khả năng tải native hay nguồn gốc an toàn.
- build_windows.ps1 gọi dotnet build hai lần nhưng không kiểm tra LASTEXITCODE. Dòng Build completed không đủ chứng minh build đạt.
- Báo cáo v52 tự xác nhận chưa build Windows; log tham chiếu v50 không xác nhận v52. Báo cáo mô tả thay đổi cơ chế bảo vệ trước đó; cần xác minh quyền sửa đổi và tính hợp lệ trước tích hợp/phát hành.

## Cổng nghiệm thu còn thiếu
1. Windows cô lập, SDK .NET 10, reference assemblies net472, kiểm tra nguồn gốc và quyền sử dụng dependency. Máy mrtoan Offline; môi trường hiện tại không có dotnet/mono/msbuild.
2. Build baseline từ bản sao được phép chỉnh sửa; lưu exit code, log, PE và hash. Không chạy ứng dụng chưa được kiểm tra; không thay đổi hoặc bỏ qua cơ chế cấp phép hiện có.
3. Xác nhận điểm tích hợp hợp lệ và hợp đồng tính năng/worker. SDK Cloudflare mới kiểm thử độc lập, không thay thế quyền cấp phép của bên thứ ba.
4. Kiểm thử dương với key thử, WinForms, SQLite, QLTK F01–F11, worker, dừng an toàn và phục hồi dữ liệu. Chỉ phát hành khi có kết quả thực tế.

Không sửa ZIP/EXE gốc, không upload mã phục hồi chưa rà soát lên kho Public. Chưa build v52, chưa xử lý lỗi compiler thực tế, chưa tích hợp SDK vào Client, chưa xuất EXE cuối.
