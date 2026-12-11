# TOOLTOAN V7.20 — Launcher xác thực khi mở

Launcher độc lập dùng SDK hiện có và HTTPS Cloudflare staging, product_id tooltoan. Không sửa Tool Xiang.exe, Runtime DLL, Java, SQLite, game hoặc Proxy. Chỉ phát hành mã Launcher tự viết; không phân phối binary Tool Xiang qua repository.

## Cài đặt
- Chỉ dùng với bản Tool Xiang mà bạn được phép sử dụng/phân phối. Tool Xiang chưa được xác nhận an toàn; thử trong Windows cô lập với dữ liệu giả.
- Tải artifact của workflow TOOLTOAN startup launcher x86 sau khi build thành công. Giải nén, chép TOOLTOAN.Launcher.exe và ToolToan.Transport.dll cùng file config nếu có vào đúng thư mục chứa Tool Xiang.exe.
- Mở TOOLTOAN.Launcher.exe. Nhập key TT-... cấp từ server hiện có. Key mới gọi activate; key đã lưu gọi verify. Mất mạng, lỗi server hoặc key bị từ chối không khởi chạy target.
- Key và ID cài đặt được lưu bằng DPAPI CurrentUser trong LocalAppData/ToolToan/XiangLauncher. Bỏ chọn ghi nhớ để xóa key lưu sau lần xác thực thành công. ID là ID cài đặt, không phải HWID bất biến. Không chia sẻ key/admin token.
- Có thể gỡ Launcher bằng cách xóa các file Launcher đã chép và thư mục dữ liệu riêng của Launcher (xóa ID có thể cần reset thiết bị trên Server).
- Chỉ xác thực lúc mở. Không kiểm tra định kỳ, không dừng tiến trình đang chạy khi thu hồi key. Không chặn trực tiếp EXE gốc: người có quyền chạy nó có thể bỏ qua Launcher. Đây không phải DRM chống sửa đổi, không phải bản đã loại mã độc.

## Build
dotnet build CloudflareClient/XiangLauncher/ToolToan.Launcher.csproj -c Release -o launcher-output

Workflow kiểm tra PE32 x86, các nhánh gate dùng response mô phỏng và khởi tạo form, không chạy Tool Xiang, không dùng key thật. Cần nghiệm thu riêng với key thử hợp lệ, key sai/hết hạn/bị khóa, mất mạng, và kiểm tra game/Proxy trên máy thử cô lập. Không gọi đây là bản phát hành đã nghiệm thu khi chưa có kết quả đó.
