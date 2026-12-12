# Kiểm thử hồi sinh Đi Buôn trên Brand Key V7.20

Mã ứng viên từ gói TRADE_HOOKS_GUARD_FIX_SOURCE có SHA-256
`a95948bbdd1df3de49f2a16853b4fb098d5e5025a85e160ce6396b15227e870a`.
Đây là mã thử nghiệm. Chưa cài vào Runtime.dat.

## Tái hiện

Từ gốc kho trên Linux, dùng JRE 21, Python 3, Bash, GNU coreutils và
[ECJ 3.40.0](https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.40.0/ecj-3.40.0.jar).

```bash
bash TradeRevive/check.sh /path/TOAN_V7.20_BRAND_KEY_TEST.zip /path/ecj-3.40.0.jar
```

Lệnh kiểm tra ZIP riêng bằng mã băm đã biết, trích JAR tạm rồi biên dịch với rt.jar Java 8 đi kèm và core.jar thật. Chạy kiểm thử với JVM 21, kiểm tra bytecode bằng -Xverify:all. Không ghi vào thư mục Client.

## Bằng chứng và giới hạn

- Đã đối chiếu SHA-256 của Runtime.dat, core.jar, mod-auto-dibuon.jar và mod-auto-farm.jar với bản đồ đi kèm. Đã phân giải các phương thức của hai lớp Buôn và Farm trên classpath thật. Không chạy bộ lập lịch game.
- Trước sửa, bài NativeDialogTest dừng ở lỗi «stale OK reused after recovery». Hộp thoại cũ còn hiển thị có thể được xem là xác nhận mới. Nay mỗi lần chết cần quan sát cả hai vị trí hộp thoại trống trước khi chấp nhận hộp thoại mới. Nếu hộp thoại đã có ngay ở lần quan sát đầu tiên, hệ thống giữ chờ. Trạng thái không hợp lệ do Farm quan sát trong lúc chờ cũng chặn xác nhận.
- Đã chạy 4.055 kiểm tra trạng thái (gồm 1.000 lần chết liên tiếp), 28 kiểm tra cầu nối và 119 kiểm tra điều phối trên dữ liệu mô phỏng. Đã điều chỉnh dữ liệu kiểm thử lần chết kế tiếp để đóng và tạo hộp thoại mới. Bài hồi quy riêng giữ lại cùng hộp thoại để xác minh không gọi lại.
- Sáu trường hợp dùng lớp hộp thoại và lệnh thật từ core.jar, qua hàm khởi tạo mặc định của TradeGemHooks với hai chủ sở hữu và ba mốc 1/5/10 giây. Đồng hồ, trạng thái, số dư và đích nhận lệnh là dữ liệu thử. Bài kiểm tra gán nút vào hộp thoại trong bộ nhớ và đếm lần gọi. Chưa kiểm chứng cửa sổ do máy chủ tạo. Chỉ nhận câu hỏi 2 ngọc trong ảnh, không tự đồng ý giá khác.
- Đã có [bộ đọc chỉ đọc](BRAND_KEY_STATE.md) chưa kiểm chứng khi đăng nhập. Còn thiếu sự kiện mở và liên kết hộp thoại với lần chết, xác nhận số ngọc có thể chi cho hồi sinh và liên kết cấu hình WinForms. Điều kiện trống trước hộp thoại không chứng minh nguồn gốc của phản hồi đến muộn. Không cài vào luồng thật khi chưa xác minh những điểm này.
- Trả quyền cho luồng cũ khi sống lại chưa chứng minh giữ thú hoặc hành trình. Cần thử trên Windows với Client được phép, tài khoản thử, theo dõi số dư, hồi sinh, thất bại, chuyển chế độ, nhiều tab, hành trình, đăng nhập và Proxy. Không phát hành gói game từ kết quả này.

## Kiểm tra lựa chọn hồi sinh qua WinForms

[Xem hướng dẫn dùng DLL gốc trên Windows](WinForms/README.md). Đã thử trên Mono với bản sao tương thích 96 DPI. Hai tiến trình lưu và đọc lại bảy lựa chọn qua tệp riêng. Java nạp bảy bản ghi qua MODS_BOOT và MODS_SCOPED cho autobuon và buon. Chế độ Ngọc cần cả tên chế độ, cờ làng tắt, chỉ số và thời gian tương ứng. Chưa cài vào Client và chưa thử giao dịch.
