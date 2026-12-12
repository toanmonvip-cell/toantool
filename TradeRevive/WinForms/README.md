# Kiểm tra bộ chọn hồi sinh V7.20 trên Windows

Đây là kiểm tra ngoại tuyến trên bảng Đi Buôn thật của Client. Không cài vào game, không cần đăng nhập và không trừ ngọc. Chỉ dùng với bản Brand Key V7.20 tin cậy, trong môi trường thử.

1. Giải nén gói kiểm tra vào một thư mục mới trống bên ngoài thư mục game.
2. **Sao chép** riêng `Tool Xiang\Tool Xiang.Runtime.dll` từ bản nền vào cạnh `Check.cmd`. Giữ nguyên tệp gốc.
3. Mở `Check.cmd` bằng tài khoản Windows thông thường. Cần .NET Framework 4.7.2 trở lên và hỗ trợ x86. Không cần mở Launcher.
4. Kiểm tra `result.txt` có cả `PASS save 7` và `PASS reload 7`. Nếu lỗi, chỉ chia sẻ loại lỗi và dòng thông báo đã che thông tin cá nhân. Không gửi DLL, dữ liệu tài khoản, key hay tệp SQLite.

DLL gốc có thể tự trích xuất thư viện SQLite đi kèm vào thư mục thử khi nạp. Chương trình thử không mở cơ sở dữ liệu. Mỗi lần thử lại dùng một thư mục trống.

## Cách kiểm tra

FormCheck khởi tạo B.c(true) trong từng tiến trình riêng và thêm bốn lựa chọn vào CboHoiSinhBuon. B.c.A() tạo từ điển gốc. TradeReviveOptions.Save bổ sung hai trường tường minh trước khi gửi. B.c.A(IDictionary) nạp số giây trước khi TradeReviveOptions.Restore nạp phương thức. Đổi về lựa chọn cũ phải xóa quyền chi ngọc bằng LEGACY. Chế độ Về làng chỉ có cờ cấu hình riêng. Client cũ đọc nhãn này thành 1 giây nên không dùng bản thử để điều khiển nhân vật.

Tệp options.txt chứa bốn trường cho mỗi lựa chọn, không có thông tin đăng nhập. Từ gốc kho mã có thể kiểm tra tệp với Java bằng:

```sh
bash TradeRevive/check.sh "$ZIP" "$ECJ" /path/to/options.txt
```

Bài thử này không gọi hàm Áp dụng lại của cửa sổ chính, không xác nhận lưu theo nhân vật hoặc đường truyền sang tiến trình đang chơi. Cần tích hợp ba lệnh Attach, Save, Restore vào vòng đời B.c tại nơi được hỗ trợ và kiểm chứng đường đi qua a.d.V(string). Chưa có phần mở hộp thoại hay giao dịch trong gói này.

Build từ gốc kho với `dotnet build TradeRevive/WinForms/FormCheck.csproj -c Release`. Bản kiểm tra Linux dùng Mono với một bản sao DLL thử riêng trả 96 DPI cho 13 chỗ gọi Control.DeviceDpi vì thư viện Mono không có thuộc tính này. Windows chỉ nhận SHA-256 DLL gốc. Không đóng gói hoặc phân phối DLL của Client.
