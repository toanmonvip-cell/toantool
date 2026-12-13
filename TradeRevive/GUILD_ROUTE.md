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

## Kết quả đối chiếu Launcher V7.20

Đã kiểm tra tệp Launcher.jar có SHA-256 `e6887baae6d576ab238c19729d71cfa555aa671bb808289419bf41b22e4d2652`. Kết quả này thay cho nhận định trước đây rằng chưa biết bảng ánh xạ. Trong phiên bản này, hai lựa chọn được phân giải cục bộ.

`ModRuntimeBridge.l1lli1lIliIiiiIliIilII(String,int)` gọi `EncryptedRuntimeLoader.LoadedRuntime.peekRuntimeAction(String,int)`, sau đó đến `resolveAction`. Kiểm tra tĩnh và gọi hàm tra cứu chỉ đọc trên bản gốc cho kết quả sau.

| Chỉ số | appjava_buon.thu_cuoi | appjava_buon.mua_gem |
| --- | --- | --- |
| 0 | Lừa 76 | Kim Cương 3592 |
| 1 | Lạc Đà 80 | Ruby 3591 |
| 2 | Bò 84 | Saphia 3590 |
| Khác | Như 0 | Như 0 |

Đã đối chiếu 0, 1, 2, 3, 238, 240, 4653 trên cả hai khóa, 14 lượt chỉ đọc. Các giá trị 3, 238, 240, 4653 trả về đúng cùng kết quả với 0. Không gọi thực thi hành động. Tên vật phẩm được đối chiếu với AutoThuongNhanConfig của JAR tham khảo. Không truyền ID làm chỉ số và không tự thêm lựa chọn 3.

### Nhận diện thú và xác nhận hàng

Lớp thực thể `IiIllli1II1lli11i11I` tách ID cá thể, mã loại, tên hiển thị và chủ. Các mã 176 và 177 nằm cùng nhóm xử lý với 131 và 132. Chưa có bằng chứng ghép mã 176 hoặc 177 với Voi Vàng. Không dùng ID vật phẩm 238 làm ID cá thể. AutoThuongNhanPetLock của bản tham khảo cũng tìm theo chữ và kiểm tra chủ.

Bản tham khảo dùng bộ đếm mua, V3 dùng thông báo đầy chung. Điều kiện cần đồng thời tên ngọc và chữ “đã đầy” trong ứng viên chưa được xác nhận. Nếu Client chỉ trả “đã đầy”, phải có bằng chứng loại hàng của lần mua hiện tại trước khi giao lại V3. Khi kiểm thử thủ công cần ghi nhận tên, mã loại thú trước và sau chuyển map, lựa chọn tại NPC, phản hồi mua thành công, đầy và hết hàng. Không ghi danh tính hoặc dữ liệu phiên.

Giữ nguyên Launcher. Cần API Client được hỗ trợ để dùng vật phẩm hành trang và chọn dòng hàng NPC theo ID, kèm kết quả thao tác, hoặc bản nhà phát triển hỗ trợ hai lựa chọn bang. Chưa có bằng chứng bản hiện tại hỗ trợ các thao tác đó qua hai khóa trên.

## Đối chiếu lựa chọn trong TabShopNew

Trong core V7.20, lớp `li1i1ll1liIIlIlI1IlII` xử lý thao tác theo dòng đang chọn. Phương thức `IIlIiIliiiillIi1lilii1lill1I(int,Object)` lấy danh sách tương ứng với tab trước khi đọc `idSelect`. Dòng vật phẩm chứa ID ở trường `i1Iill11iIIiilI11l`. Vị trí dòng có thể khác ID. Lệnh 6 có nhiều nhánh dùng vật phẩm. Lệnh 2 xử lý số lượng, 3 và 31 có đường mua một đơn vị. Bấm nút chưa chứng minh Client đã chấp nhận hoặc máy chủ đã xử lý.

Chạy buildtools/GuildSelection.java bằng JDK 21 và ASM 9 với lớp TabShopNew gốc và đường dẫn đầu ra riêng, cùng bản core đã biên dịch từ src. Không ghép riêng với V3 cũ. Công cụ kiểm tra SHA-256 đầu vào. Điểm đọc đính kèm giữ nguyên chỉ số được chọn, không gọi lệnh, không đổi hàng và không sửa Launcher.

Ứng viên chờ thấy thao tác thủ công trên dòng hành trang 238, rồi thấy Voi Vàng đúng chủ trong 15 giây. Sau đó cần thao tác trên dòng 4653 ở tab mua 1 và thông báo mới ghi rõ Ngọc Trai Đen đã đầy trong 10 giây. Khoảng 10 giây này chỉ giới hạn tuổi thông báo, không đọc vàng hay đổi map. ID tab 1 dựa trên JAR tham khảo. Chưa xác nhận giao diện NPC thực tế dùng đúng tab, dạng thông báo hoặc đường gọi này. Khi không khớp thì giữ tại NPC. Không coi mốc thời gian là xác nhận giao dịch.

Kiểm tra ngoại tuyến đã nạp lớp đã sửa với -Xverify:all và đối chiếu chuỗi opcode. Chỉ phương thức trên có thêm sáu chỉ thị. Cần kiểm tra tại NPC bằng tài khoản thử nghiệm trước khi nối thao tác tự động. Không dùng bản mã nguồn này như gói cài đặt.
