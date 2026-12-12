# Kiểm tra bộ chọn hồi sinh V7.20 trên Windows

Đây là kiểm tra ngoại tuyến trên bảng Đi Buôn thật của Client. Không cài vào game, không cần đăng nhập và không trừ ngọc. Chỉ dùng với bản Brand Key V7.20 tin cậy, trong môi trường thử.

1. Giải nén gói kiểm tra vào một thư mục mới trống bên ngoài thư mục game.
2. **Sao chép** riêng `Tool Xiang\Tool Xiang.Runtime.dll` từ bản nền vào cạnh `Check.cmd`. Giữ nguyên tệp gốc.
3. Mở `Check.cmd` bằng tài khoản Windows thông thường. Cần .NET Framework 4.7.2 trở lên và hỗ trợ x86. Không cần mở Launcher.
4. Kiểm tra `result.txt` có cả `PASS save 7` và `PASS reload 7`. Nếu lỗi, chỉ chia sẻ loại lỗi và dòng thông báo đã che thông tin cá nhân. Không gửi DLL, dữ liệu tài khoản, key hay tệp SQLite.

DLL gốc có thể tự trích xuất thư viện SQLite đi kèm vào thư mục thử khi nạp. Chương trình thử không mở cơ sở dữ liệu. Mỗi lần thử lại dùng một thư mục trống.

## Cách kiểm tra

Gói ZIP ở commit 54f847b chỉ kiểm tra bảng B.c. Mã nguồn mới dùng cửa sổ a.d với C.c = 9 trong Tool Xiang.Runtime.dll gốc. Sau khi cửa sổ nạp loadedOptions, BindTradeForm bổ sung bốn mục và khôi phục phương thức từ cả chỉ số lẫn số giây. Mỗi cửa sổ giữ riêng lựa chọn cuối trước khi các control bị hủy.

Hàm Áp dụng a.d.A(object,EventArgs) tạo lại string_0 từ các mục gốc. Cần đăng ký BindTradeForm trước trình nhận Event_0 của từng dòng để bổ sung phương thức và cờ về làng sau bước tạo chuỗi. Bốn lựa chọn ngoài Ngọc ghi LEGACY để xóa lựa chọn Ngọc cũ. Về làng chỉ lưu cờ, vì bộ đọc gốc diễn giải nhãn này thành 1 giây.

FormCheck dùng trình nhận ngoại tuyến gọi C.b.J(string,string) với dữ liệu từng dòng thử. Chương trình kiểm tra giữ nguyên trường stand rồi xuất riêng bốn trường hồi sinh vào options.txt. Tiến trình thứ hai mở lại cửa sổ với các trường này. Kiểm tra Java dùng lệnh sau từ gốc kho.

```sh
bash TradeRevive/check.sh "$ZIP" "$ECJ" /path/to/options.txt
```

Build bằng `dotnet build TradeRevive/WinForms/FormCheck.csproj -c Release`. Lần chạy Linux dùng Mono với bản sao thư viện System.Windows.Forms hỗ trợ DeviceDpi 96. DLL Client vẫn giữ nguyên. Chưa kiểm tra Windows, SQLite hoặc phiên Java đang chơi. Client đang chạy chưa đăng ký BindTradeForm.
