# Buôn bang — bản ứng viên nạp hàng thủ công

Đã tích hợp vào Runtime.dat của bản thử riêng TOAN_GuildV3_Manual_TEST.zip. Chưa nghiệm thu Windows hoặc game. Không cài riêng AppManager vào bản cũ vì V3 cũ sẽ tiếp tục buôn thường dù giao diện hiển thị tuyến bang.

## Phạm vi

- Áp dụng cấu hình sau đăng nhập, khi V3 ở giai đoạn 0. Chế độ theo dõi kho độc lập với tuyến bang. Khung giờ 10h đến trước 16h giờ Việt Nam áp dụng cả lúc dắt. Hết giờ thì dừng di chuyển. Không có bộ đếm giới hạn chuyến.
- V3 dùng đích mua 52 và tọa độ (336,432) theo bảng tuyến của Xiang. Hai map mua 19 và 39 không được chọn làm đích. Không thay thuật toán tìm đường qua map trung gian.
- Người thử phải tự xác nhận quyền Bang chủ, tự dùng Voi Vàng, mua Ngọc Trai Đen và bán hàng. Chưa tự khởi động chuyến kế tiếp. Không đo lượng hàng qua số vàng.
- Tại NPC, chờ thấy Voi Vàng đúng chủ sau thao tác dùng vật phẩm. Chỉ xét thông báo đầy chung của V3 sau khi kiểm tra dòng mua 4653 và hàm mua của Client đã trả về.
- Khi khớp, gọi hàm chuyển pha gốc của V3 và dùng TradeEscort trong pha 2. Dừng ở map 8, khi mất dấu thú, đổi ID hoặc đổi phiên. Chưa xác minh ID thú qua chuyển map, thông báo đầy hàng, hồi sinh khi dắt và giao dịch thật.

## Cần xác minh trước khi tự mua

AutoThuongNhanConfig.setAnimalVoi của JAR tham khảo đặt 238 cho sử dụng, 240 cho mua voi và 4653 cho hàng. Xiang giải quyết appjava_buon.thu_cuoi và appjava_buon.mua_gem qua ModRuntimeBridge theo chỉ số lựa chọn. Cần bảng ánh xạ chính thức hoặc API của Xiang liên kết các thao tác với đúng vật phẩm và phản hồi mua. Không gửi ID thay chỉ số. Không gọi giao dịch từ mã tham khảo.

## Ghép mã trong cây nguồn được phép

1. Áp dụng TradeSupport.patch vào nguồn Java gốc. Biên dịch cùng src với target Java 8 và các phụ thuộc Client.
2. Áp dụng WinForms/GuildRoute.patch bằng git apply --unidiff-zero trong Project C# đã phục hồi có TradeReviveOptions. Chỉ áp dụng trên cùng bản nguồn. BuildPair.proj cần TradeReviveOptions=true.
3. Chạy buildtools/GuildRoute.java bằng JDK 21 với ASM 9, đối số là đường dẫn lớp ModAutoTradeV3.class gốc và tệp đầu ra riêng. Bước này kiểm tra SHA-256 đầu vào và giữ các kiểm tra quyền gốc. Trong bản nền đã kiểm tra, tên .bin chỉ có trong manifest. Tệp thực trong ZIP là bundles/mod-auto-dibuon.jar và khớp SHA-256 nguồn. Thay riêng lớp V3 trong JAR thử nghiệm, cập nhật kích thước và SHA-256 nguồn trong manifest.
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

Bản tham khảo dùng bộ đếm mua. Ứng viên dùng hai dạng thông báo của V3 sau khi đối chiếu vật phẩm, không cần tên ngọc trong thông báo. Phải kiểm chứng thực tế vì một thông báo chung có thể thuộc thao tác khác.

Giữ nguyên Launcher. Cần API Client được hỗ trợ để dùng vật phẩm hành trang và chọn dòng hàng NPC theo ID, kèm kết quả thao tác, hoặc bản nhà phát triển hỗ trợ hai lựa chọn bang. Chưa có bằng chứng bản hiện tại hỗ trợ các thao tác đó qua hai khóa trên.

## Đối chiếu lựa chọn trong TabShopNew

Trong core V7.20, lớp `li1i1ll1liIIlIlI1IlII` xử lý thao tác theo dòng đang chọn. Phương thức `llil11il1iII1lI(int,int)` lấy danh sách tương ứng với tab trước khi đọc `idSelect`. Dòng vật phẩm chứa ID ở trường `i1Iill11iIIiilI11l`. Vị trí dòng có thể khác ID. Lệnh 6 có nhiều nhánh dùng vật phẩm. Lệnh 2 xử lý số lượng, 3, 31 và 34 có đường mua một đơn vị. Bấm nút chưa chứng minh Client đã chấp nhận hoặc máy chủ đã xử lý.

Chạy buildtools/GuildSelection.java bằng JDK 21 và ASM 9 với lớp TabShopNew gốc và đường dẫn đầu ra riêng, cùng bản core đã biên dịch từ src. Không ghép riêng với V3 cũ. Công cụ kiểm tra SHA-256 đầu vào. Điểm đọc đính kèm giữ nguyên chỉ số được chọn, không gọi lệnh, không đổi hàng và không sửa Launcher.

Ứng viên chờ thấy thao tác thủ công trên dòng hành trang 238, rồi thấy Voi Vàng đúng chủ trong 15 giây. Sau đó cần thao tác trên dòng 4653 ở tab mua 1 và thông báo mới chứa “hành trang đầy” hoặc “đã đầy” trong 10 giây. Khoảng 10 giây này chỉ giới hạn tuổi thông báo, không đọc vàng hay đổi map. ID tab 1 dựa trên JAR tham khảo. Chưa xác nhận giao diện NPC thực tế dùng đúng tab, dạng thông báo hoặc đường gọi này. Khi không khớp thì giữ tại NPC. Không coi mốc thời gian là xác nhận giao dịch.

Đã sửa điểm quan sát từ hàm (int, Object) sang (int, int). Cả ba vị trí mua đều đối chiếu ID và số lượng trước khi hàm gốc chạy. Chỉ ghi nhận khi hàm trả về bình thường. Không tự gọi hàm mua. Đã kiểm tra nạp lớp với -Xverify:all. Chưa có xác nhận từ máy chủ hoặc nghiệm thu Windows.

## Bản thử nạp hàng thủ công

SHA-256 của ZIP riêng là `9fbdb775d28dd3eb990a58a40dec1f0760663afb14934550ba22611694318de6`. Kiểm tra CRC 204 tệp, đối chiếu các lớp ứng viên trong core.jar và mod-auto-dibuon.jar. Launcher gốc nạp được lớp giao diện, thông báo và V3 ngoại tuyến. Chưa thử chuyển map, NPC, giao dịch hoặc thú trong game.

GuildSelection nhận thêm cặp đường dẫn lớp thông báo gốc và đầu ra để quan sát phản hồi. Với lệnh Dùng, chỉ ghi nhận sau khi hàm Client tương ứng trả về với ID 238. Hàm trả về không xác nhận thành công trên máy chủ.

Giải nén riêng. Thử một nhân vật Bang chủ trong giờ bang. Tắt tự mua thú và chọn hồi sinh thường nếu không muốn chi ngọc. Bật theo dõi kho rồi áp dụng lại sau đăng nhập. Nên quan sát thủ công trước khi bật tuyến dắt thử nghiệm. Tệp TOAN-GuildWatch.log trong thư mục user.home của Java chỉ ghi thời điểm, mã lớp tạm và loại sự kiện. Giới hạn 1 MiB. Không ghi nội dung thông báo, tài khoản hoặc số dư.

- WATCH_ON xác nhận đã nhận cấu hình theo dõi.
- SELECT_238 và USE_RETURNED_238 phân biệt chọn thú với hàm Dùng đã trả về.
- SELECT_4653_TAB_n cho biết số tab thực. BUY_RETURNED_4653 chỉ ghi khi tab 1 và đối chiếu được ID mua cùng số lượng dương.
- FULL_NOTICE, OUT_OF_STOCK, BUY_REFUSED là phân loại thông báo trong 15 giây sau thao tác. Chưa chứng minh quan hệ với giao dịch cụ thể.
- Để thử dắt, bật tuyến bang và áp dụng sau đăng nhập trước khi thả voi, khi chưa có chuyến hoạt động. Bán thủ công. Không cài đè lên bản đang chạy.

## Hồi sinh khi mất dấu Voi Vàng

Bản TOAN_GuildV3_Revive_TEST.zip có SHA-256 `d49d6600a7fd57dfe495e988ce8ae10aebba960483a49c830de605176499b437`. Chỉ thay lớp BrandKeyStateSource trong core.jar so với bản thử thủ công, cùng các tệp kiểm tra toàn vẹn liên quan.

- Chỉ áp dụng cho chuyến bang đã chuyển sang pha dắt V3. Bản thử dừng ở map bán, chưa xác nhận hồi sinh trong pha bán. Vẫn thả voi và mua bán thủ công.
- V3 ghi nhận voi khi nhân vật còn sống. Chấp nhận lần thấy gần nhất tối đa 2 giây trước khi xác định chết. Mốc này không cộng vào thời gian chờ. Khi chưa thấy lại voi, vẫn có thể xác nhận tiêu 2 ngọc nếu không có dấu hiệu mâu thuẫn và phiên, quyền điều khiển, map, khu, lựa chọn Ngọc và chuyến vẫn hợp lệ. Thú có thể đã mất thật. Không có hạn mức chi theo ngày.
- Khi sống lại, chỉ tiếp tục khi tìm thấy đúng voi. Nếu Client dựng lại đối tượng, phải khớp ID, lớp, nhãn, tên chủ và nhân vật, đối tượng cũ đã rời bản đồ. Nếu không xác minh được, dừng chờ và kiểm tra thủ công.
- Khi bật theo dõi, DEATH_ESCORT_PINNED ghi nhận đã giữ thông tin chuyến. DEATH_NO_RECENT_ESCORT báo thiếu bằng chứng. REVIVE_OK_CALLED chỉ chứng minh gọi OK. ALIVE_WAITING_FOR_ELEPHANT và ALIVE_ESCORT_RESTORED phân biệt chờ voi với đã xác nhận lại voi.
- Chưa nghiệm thu bằng tài khoản game. Kiểm tra với một tab thử, đối chiếu chi phí và xác nhận chỉ có một OK cho mỗi lần chết. Không bấm đồng thời trong lúc chờ.

## Quét lại thú khi dắt bang

TOAN_GuildV3_Scan_TEST.zip · SHA-256 `7f04d583d550de648a71debd2b07a19a63a28a96c9eb93a73a0a4bd0913f5b25`

- Thả voi, mua hàng và bán thủ công. Chỉ ghi nhớ chuyến sau khi nhận đúng voi, đúng chủ và thấy tín hiệu đầy hàng. Khi dắt, dùng hàm tìm thú của Xiang, yêu cầu đúng loại đã ghi nhận và một thú duy nhất khớp chủ. ID có thể đổi. Chưa có ID chuyến phía máy chủ để phân biệt một voi khác cùng loại, cùng chủ.
- Sau ALIVE_SCAN_ESCORT, quét như khi chuyển map. Nếu mất dấu sau chuyển map, đợi ít nhất 2 giây rồi gọi hàm quay map của V3 về nơi đã thấy thú. Nếu mất dấu ngay trên cùng map, đợi thêm điều kiện 60 vòng quét. RETURN_FOR_ESCORT ghi nhận lệnh quay lại. OWNED_ESCORT_FOUND ghi nhận tìm được thú. Không mua thay thế.
- Kết nối lại trong cùng phiên chạy cần áp dụng lại Buôn bang trong 5 phút kể từ lần thấy thú cuối, cùng nhân vật và hai chỉ số cấu hình của TradeSupport. Không lưu quyền chi ngọc. Nếu không khớp, dừng chờ. Tắt tuyến bang xóa dấu chuyến. Không hỗ trợ khôi phục sau khi đóng tab.
- Đã kiểm tra biên dịch Java 8, nạp lớp ngoại tuyến, CRC 204 tệp. Chưa nghiệm thu Windows. Thử đổi map, chết rồi sống lại, kết nối lại và kiểm tra khi có nhiều thú cùng khu. Đối chiếu chủ, hàng và số lần trừ ngọc bằng tài khoản thử.

## Arrival TEST

SHA-256 của TOAN_GuildV3_Arrival_TEST.zip trước mã hóa `656142aae187bce633632fc2a99adbfb5985f66c565becac6e9a65985e27f890`.

- Dùng voi, mua và bán vẫn thủ công. Mở theo dõi và áp dụng Buôn bang sau đăng nhập, trước khi thả. Trong khung giờ 10–16 giờ Việt Nam, tại NPC map 52, dùng voi rồi chờ OWNED_238_SPAWNED trước khi mua. NATIVE_ACTION ghi mã nút và ID vật phẩm. BUY_RETURNED_4653 chỉ cho biết hàm mua đã trả về.
- Theo dõi hai điểm ghi thông báo nhận chuỗi, kể cả khi tắt ghi log. Trong 10 giây sau thao tác mua, ghi nhận tín hiệu đầy mới, kể cả khi nội dung lặp. Phản hồi từ chối hoặc hết hàng chặn chuyển pha cho lượt mua đó. Liên hệ theo thời gian và trạng thái, chưa có mã giao dịch từ máy chủ.
- HANDOFF_4653_TO_V3 đánh dấu bắt đầu dắt. Tại map 8 dùng TradeEscort.saleX/Y và hàm di chuyển V3, chờ voi tối đa hai giây rồi quay đón nếu thấy voi ở xa. AT_SALE_WITH_ESCORT chỉ cho biết nhân vật trong khoảng 15 đơn vị tới điểm bán và thú trong khoảng 60 đơn vị tới nhân vật. Cần xác minh tọa độ với NPC bang trên Windows.
- Dừng tại điểm bán. Sau khi tự bán thành công, tắt tuyến và áp dụng rồi bật lại và áp dụng để bắt đầu chuyến khác. Không tự xác định bán thành công khi thú biến mất. Không có giao dịch thử trên máy chủ. Không đổi hồi sinh hoặc các cấu hình Xiang cũ.

## GemLink TEST

Manager dùng CboHoiSinhBuon → Method4854 → TradeReviveOptions.Save → Method584 → Method336. Cấu hình lưu theo dòng có thể khác cấu hình thực gửi đến Java. Chỉ phiên TCP duy nhất được xác nhận bằng HasSingleTradeBinding mới nhận trực tiếp lựa chọn Ngọc. Cấu hình mặc định và khởi động chờ dùng LEGACY. Sau đăng nhập, áp dụng lại khi còn sống và đang Đi Buôn.

TOAN-Revive.log trong user.home ghi thời gian, mã bộ nạp lớp và sự kiện. FRAME_GEM_10 là cấu hình nhận được, ARMED_GEM_10 là đã thấy nhân vật sống trong phiên V3 với lựa chọn hợp lệ. WAIT_GEM_10 tính từ khi phát hiện chết. Chỉ duy trì quyền đang có bằng hàm gốc của V3. Hộp thoại khác còn mở khi hết thời gian chờ sẽ chặn thao tác. OPEN_CALLED và OK_CALLED chỉ phản ánh lệnh giao diện. ALIVE chỉ phản ánh đã sống, chưa xác nhận giao dịch. Chưa nghiệm thu trong game.

## GemV3 TEST

SHA-256 ZIP trước mã hóa `0ce827c38b28164f7c47af6f0751fcb7dacdafa1fc2993d61848fe6b12090551`.

ModAutoTradeV3 kiểm tra v3GemSelected trước nhánh appjava_buon.hoi_sinh. Farm cũng bỏ qua vật phẩm khi V3 đang giữ quyền, tự động hóa bật, nhân vật đã chết và cấu hình Java hợp lệ là Ngọc. Việc này không cấp quyền tiêu ngọc. Chỉ reviveTick của phiên đang dắt thú mới có thể xác nhận. Không thêm nơi gọi OK cho ModAutoTrade cũ. Nếu Java nhận LEGACY, hành vi cũ vẫn chạy. Áp dụng khi còn sống sau đăng nhập. Kiểm tra FRAME_GEM_10 và ARMED_GEM_10 cùng mã trong TOAN-Revive.log. Chưa xác minh trong game.

## Smooth8 TEST

Bản thử Buôn thường V3, SHA-256 ZIP trước mã hóa `d8823c1e6bc7d78213be222de73122ae9f36001d25b537557cbcfe3209eec78c`.

Dùng buildtools/SmoothSale.java với ASM để xử lý TradeEscort.class gốc trước khi đóng core.jar. Chỉ bỏ stopWalking và chờ 400 ms khi vừa đến điểm trung gian trên map 8, stage 1, chưa chờ và còn cách đích hơn 48 đơn vị. Giữ khoảng phát lệnh 750 ms, giới hạn đường ngắn, kiểm tra choáng, đón thú và điều kiện bán. Không điều chỉnh tốc độ nhân vật. Chưa đo độ mượt hoặc nghiệm thu bán trong game.

## Direct8 TEST thay thế Smooth8

Buôn thường map 8 dùng nhánh di chuyển thông thường, bỏ dừng khi vào map, dùng ngưỡng đón thú 84/40, không chia bước 48 và không chờ 400 ms. Giữ nguyên beforeSale, điều kiện khoảng cách thú tới NPC, xử lý choáng, bán và quay lại. Buôn bang giữ cách cũ. Kiểm tra lớp Java ngoại tuyến, chưa nghiệm thu trong game. SHA-256 ZIP trước mã hóa `0abd6924ba4ed5edd790df8d02efa3bdd915f167ac323247c09e15b56c6b7757`.
