# Buôn bang — bản ứng viên nạp hàng thủ công

Chưa tích hợp vào Runtime.dat. Không cài riêng AppManager vào bản cũ vì V3 cũ sẽ tiếp tục buôn thường dù giao diện hiển thị tuyến bang.

## Phạm vi

- Áp dụng cấu hình sau đăng nhập, khi V3 ở giai đoạn 0. Chế độ theo dõi kho độc lập với tuyến bang. Khung giờ 10h đến trước 16h giờ Việt Nam áp dụng cả lúc dắt. Hết giờ thì dừng di chuyển. Không có bộ đếm giới hạn chuyến.
- V3 dùng đích mua 52 và tọa độ (336,432) theo bảng tuyến của Xiang. Hai map mua 19 và 39 không được chọn làm đích. Không thay thuật toán tìm đường qua map trung gian.
- Người thử phải tự xác nhận quyền Bang chủ, tự dùng Voi Vàng, mua Ngọc Trai Đen và bán hàng. Chưa tự khởi động chuyến kế tiếp. Không đo lượng hàng qua số vàng.
- Sau khi thấy chưa có thú ở NPC, mã chờ thú của nhân vật có nhãn Voi Vàng và một thông báo mới chứa cả tên Ngọc Trai Đen và cụm “đã đầy”. Đây là giả thiết cần đối chiếu với game. Thông báo chung hoặc tên hiển thị khác sẽ không kích hoạt. Tên hiển thị không chứng minh được ID vật phẩm.
- Khi khớp, gọi hàm chuyển pha gốc của V3 và dùng TradeEscort trong pha 2. Dừng ở map 8, khi mất dấu thú, đổi ID hoặc đổi phiên. Chưa xác minh ID thú qua chuyển map, thông báo đầy hàng, hồi sinh khi dắt và giao dịch thật.

## Cần xác minh trước khi tự mua

AutoThuongNhanConfig.setAnimalVoi của JAR tham khảo đặt 238 cho sử dụng, 240 cho mua voi và 4653 cho hàng. Xiang giải quyết appjava_buon.thu_cuoi và appjava_buon.mua_gem qua ModRuntimeBridge theo chỉ số lựa chọn. Cần bảng ánh xạ chính thức hoặc API của Xiang liên kết các thao tác với đúng vật phẩm và phản hồi mua. Không gửi ID thay chỉ số. Không gọi giao dịch từ mã tham khảo.

## Ghép mã trong cây nguồn được phép

1. Áp dụng TradeSupport.patch vào nguồn Java gốc. Biên dịch cùng src với target Java 8 và các phụ thuộc Client.
2. Áp dụng WinForms/GuildRoute.patch bằng git apply --unidiff-zero trong Project C# đã phục hồi có TradeReviveOptions. Chỉ áp dụng trên cùng bản nguồn. BuildPair.proj cần TradeReviveOptions=true.
3. Chạy buildtools/GuildRoute.java bằng JDK 21 với ASM 9, đối số là đường dẫn lớp ModAutoTradeV3.class gốc và tệp đầu ra riêng. Bước này kiểm tra SHA-256 đầu vào và giữ các kiểm tra quyền gốc. Cần quy trình đóng gói được nhà phát triển hỗ trợ cho mod-auto-dibuon.bin.
4. Đã kiểm tra biên dịch C# có cảnh báo, nạp lớp bằng -Xverify:all, 1.440 phút trong ngày và bốn lần chuyển cấu hình ngoại tuyến. Chưa nghiệm thu Windows hoặc máy chủ.
