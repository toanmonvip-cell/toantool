# V7.21 — Kiểm tra bản nền Brand Key V7.20

Dùng ZIP riêng của chủ dự án. Không đưa Client hoặc dữ liệu người chơi vào Git. Từ thư mục gốc kho mã, chạy các lệnh sau với Python 3 và .NET SDK 10. Đặt biến ZIP và ROOT lần lượt trỏ tới tệp đã ghép và thư mục đã giải nén.

```sh
python3 Packaging/BrandKeyV720/verify.py "$ZIP" --extracted "$ROOT"
python3 -B Packaging/BrandKeyV720/test_verify.py "$ZIP" -v
dotnet build CloudflareClient/XiangLauncher/ToolToan.Launcher.csproj -c Release --artifacts-path /tmp/brandart -o /tmp/brandbuild
```

## Kết quả trên bản cung cấp

- SHA-256 726f2e9c0f5ae03c07e919b0c752a535b92f6d6bd77afa30b5fdcdf0d49f224e, 48.351.044 byte. CRC đạt 204 mục. Đã đối chiếu 203 mã băm trong manifest và so từng tệp giải nén với ZIP. Có 196 tệp trong Tool Xiang.
- Đã kiểm CRC Launcher.jar, Runtime.dat và 14 JAR bên trong. Năm lớp kiểm tra có major version 52 (Java 8).
- Đã kiểm thử gói thật, đảo thứ tự hai phần, cắt ngắn ZIP và thay đổi Runtime.dat trong bản sao tạm. Các kiểm thử này chỉ đánh giá tính toàn vẹn bản nền.
- Commit 1c596fd2c3b23b5722f285dcddb11edf8798023b build Release PE32 x86 thành công trên Linux. EXE build có SHA-256 khác bản đóng gói. Kết quả ilspycmd -il của EXE và ToolToan.Transport.dll lần lượt trùng với bản cung cấp. Chưa xác minh tương đương tài nguyên hay thực thi. Không thay bản gốc.

## Kết quả đọc IL và bytecode

- Tool Xiang.Runtime.dll, B.c, CboHoiSinhBuon tạo mảng 3 mục ở IL_041a. Nhánh đọc IL_0041–0088 tách nhãn theo dấu cách, lấy số đầu, mặc định 1. Nhánh nạp IL_01a8–01dc dựng lại chuỗi từ số. Thêm hậu tố Ngọc sẽ mất thông tin về phương thức. Cần lưu riêng theo nhân vật, mặc định dữ liệu cũ không cấp quyền dùng ngọc.
- core.jar, mod.iIililIIl1iIli ánh xạ db_hs sang 1/5/10 và giới hạn db_hs_sec trong 1–15. LoginCodec đọc cfg_revive_seconds cho bộ đếm Farm. Không có bằng chứng ba trường này truyền quyền chi ngọc.
- ModAutoTrade và ModAutoTradeV3 đều xét trạng thái 4. Nhánh cũ lặp thao tác vật phẩm. V3 ghi trạng thái hành trình khi chết và sau khi rời trạng thái chết, có kiểm tra cờ Farm. Cần xử lý trước các nhánh này và kiểm tra trạng thái sống, thú buôn, hành trình thực tế theo từng phiên.
- Lớp i1i11I1iil1lIl trong core.jar có xử lý lệnh Hồi sinh riêng với Về làng. Chưa xác minh được callback nhận diện đúng xác nhận chi ngọc cho lần chết cụ thể. BossK2 xử lý săn Boss. Không suy diễn lệnh xác nhận từ ảnh, giá 2 ngọc hoặc nút OK chung.

## Chưa đủ điều kiện phát hành

Kho mã có Launcher. Cần mã nguồn hoặc điểm mở rộng được hỗ trợ cho lưu cấu hình, điều phối hai luồng Buôn với Farm và liên kết hộp thoại gốc. Chưa sửa Client hay kích hoạt tiêu ngọc. Chưa chạy Windows, xác thực, đăng nhập, Proxy, thử đủ bảy lựa chọn, nhiều phiên, từ chối, mất kết nối, đổi chế độ, không chi trùng hoặc bảo toàn hành trình. Cần Windows x64 hỗ trợ Launcher x86 và Java x64 đi kèm cùng môi trường game thử được phép.
