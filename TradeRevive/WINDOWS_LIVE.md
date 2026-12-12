# Nghiệm thu Windows cho hồi sinh khi Đi Buôn

Trạng thái ban đầu của mọi ca là CHƯA CHẠY. Bản nền 7.20 chỉ dùng quan sát và thao tác gốc. Không cài FormCheck vào Client. Không thử lệnh dịch vụ. Các bước cần callback hoặc bản tích hợp phải đánh dấu BỊ CHẶN nếu thiếu.

## Dấu vết kỹ thuật trên bản nền

Tool Xiang.Runtime.dll SHA-256 `d76edc920b1a72d4cde6e8363c277f4b57ad7bdd9af3fdcbc0b5d6c41550398e`. Các vị trí dưới đây là kết quả đọc IL, chưa chứng minh đường chạy hay API mở rộng được hỗ trợ.

| Phương thức hoặc RVA | Quan sát và điều cần kiểm chứng |
|---|---|
| C.b tại 0x1163c0 | Hai nơi tạo a.d tại IL_02d6 và IL_03f0, đăng ký Event_0 tại IL_0349 và IL_0424 qua C.b/P.A và C.b/p.A. |
| C.b tại 0x117a98 | Tạo a.d tại IL_015e, đăng ký C.b/R.A tại IL_0533. Cần xác định đường nào mở tính năng 9 và có bảng modernTrade đã nạp. Cần mã nguồn chủ hoặc callback nhà cung cấp cho phép gọi BindTradeForm đúng một lần trước trình nhận của dòng. Event_0 tự nó không cung cấp callback tạo cửa sổ. |
| C.b.A tại 0x118778 | Sau J tại IL_024d, với featureType2 = 9, C.b.C(row) gọi d(row) tại RVA 0x106aec. Nếu đúng, ghép tiền tố q(row) với cấu hình tại IL_0439–0442. Nếu sai, gọi S(string) tại IL_0458. Z() tại 0x1112b4 trả emptyModeSwitchKeys cho 9. Không suy ra mọi khóa đều được giữ. |
| A.H.B tại 0x11c4c | IL_047d của hàm trên đưa danh sách một dòng vào B. B gọi C tại 0x14a50, C gọi A(row,string) tại IL_008a. A tại 0x8304 dùng rowsBySession, rowsByClient và connectedClients. Có nhiều đường gửi. Số dòng trả về chưa chứng minh Java áp dụng. |
| A.H.B(row,string) tại 0x8b5c | Được gọi tại IL_0593 của A. Tìm khóa phiên theo dòng, đọc pendingSessionPayloads, có nhánh ghép dữ liệu mới với phần chuỗi trước rồi set_Item. Chưa chứng minh phần giữ lại chứa khóa Ngọc. Kiểm tra cả sau khi nối lại. |
| LoginCodec.frame và BrandKeyStateSource | Đối chiếu sau xử lý MODS_BOOT, MODS hoặc MODS_SCOPED. current là dữ liệu tĩnh, không chứng minh chủ phiên. Cần sự kiện cấu hình đã áp dụng kèm danh tính phiên và nhân vật từ Client. Chỉ bind trên luồng Client sau đăng nhập và xác minh chủ. Đóng đúng observer cũ bằng close() khi mất kết nối, đổi nhân vật hoặc đăng xuất, bỏ điều phối và hộp thoại cũ. Sau kết nối lại cần xác nhận lại cấu hình, bind mới và quan sát sống trước khi ghi nhận chết. Chưa có nơi gọi trong Client. |

## Điểm kiểm tra trước khi bật giao dịch

Trong bản tích hợp được phép, giữ chi tự động tắt trong các bước sau. Kết quả hiện tại mới có ở [mức cấu hình ngoại tuyến](BRAND_KEY_STATE.md#quyền-điều-khiển-và-hồi-sinh-dùng-chung).

- Ghi nhãn phương thức và thời gian của từng tab ở lúc Áp dụng, lúc gửi và sau LoginCodec.frame. Đối chiếu cả khi thay đổi tab giữa hai bước. Khi kết nối lại, bản chờ phải mang LEGACY dù lựa chọn Ngọc còn hiển thị trên dòng đã lưu. Chỉ nhận lại lựa chọn Ngọc từ một lần áp dụng hợp lệ cho phiên hiện tại. Kiểm tra cả trường hợp nhiều liên kết cùng trỏ tới một dòng.
- Quan sát farmRevive và farmReviveDelayMs trước nhánh hồi sinh chung của Farm, trước TradeSupport.beforeTick và sau khi V3 kiểm tra quyền. Đặc biệt đối chiếu khi Farm được đặt 1 giây và Đi Buôn được đặt 5 hoặc 10 giây. Nếu Farm đã thực hiện thao tác hoặc không xác định được trạng thái giao dịch, dừng ca tự động. Không thử xác nhận lại.
- Ghi nhận thay đổi tradeV3LeaseId khi quyền điều khiển bị thu hồi trong lúc chờ. Cờ V3 còn bật không đủ để tiếp tục. Sau khi mất quyền, không dùng mẫu thú cũ. Chỉ đối chiếu lại bằng dữ liệu chủ thú và mã chuyến có thẩm quyền.

## Trình tự và bằng chứng cần lưu

1. Trên Windows dùng bản nền đã đối chiếu hash, Launcher gốc và hai tài khoản thử A, B trong môi trường được phép. Dùng ngọc thử có quyền chi, tắt mua tự động và các nguồn chi khác. Giữ nguyên Proxy và mạng. Ghi phiên bản, giờ UTC, bí danh tab và phiên A1, B1. Không lưu tài khoản, khóa phiên thật, chuỗi đăng nhập hay toàn bộ cấu hình. Chỉ dùng giao diện, lịch sử giao dịch và nhật ký được nhà cung cấp hỗ trợ.
2. Quan sát chuyến đang chạy. Ghi chủ điều khiển, thú, hàng, bản đồ, điểm tiếp theo và số dư hiển thị. Tách riêng số dư có thể chi theo API hoặc sổ giao dịch được nhà cung cấp xác nhận. Nếu thiếu nguồn này, ghi chưa biết. Khi chết ghi thời gian, HP và trạng thái. Không nhấn nút nếu chưa rõ lần nhấn đầu có thể chi ngay và chưa có quyền chi thử. Nếu có quyền, thao tác thủ công một lần trên giao diện gốc. Ghi thời điểm mở, giá thực tế và mọi thay đổi trước xác nhận. Nếu trừ ngay, dừng tự động hóa và đối soát.
3. Nếu có hộp thoại, chọn Hủy trước, kiểm tra không ghi nợ. Mở lại thủ công nếu game cho phép, xác nhận một lần với ngọc thử. Đối chiếu phản hồi thành công, một bút toán đúng giá, cập nhật số dư khả dụng và trạng thái sống với HP dương. Không thử lại khi kết quả chưa rõ. Ảnh hộp thoại hoặc chênh lệch số dư hiển thị riêng lẻ chưa đủ. Cần tài liệu hoặc callback cho nút llil11il1iII1lI(int,int), hộp thoại I11I11lI11liliIli1 và kết quả gắn đúng phiên, nhân vật, lần chết và giao dịch.
4. Khi có điểm đăng ký hỗ trợ, vẫn tắt chi tự động. Mở hai tab, A chọn Ngọc 5, B thường 5. Theo dõi bốn khóa dưới đây tại Event_0, sau ghép dòng, cấu hình chờ và sau LoginCodec. Đổi A sang thường 5 khi đang chơi và khi ngắt phiên bằng chức năng thử chính thức. Kết nối lại A2, mở lại cấu hình, đổi nhân vật trong tab, đăng xuất rồi mở lại Client. Kiểm tra B không đổi, A2 nhận LEGACY và phản hồi muộn A1 không tác động. Đảo vai hai tab. Nếu thiếu bằng chứng ở đầu nhận, không bật chi.
5. Chỉ khi các bước trên đạt và có callback được phép cho vòng đời, giao dịch và tiếp tục chuyến mới thử tự động. Với từng chế độ, đo từ sự kiện chết đã xác nhận tới thao tác đầu bằng đồng hồ đơn điệu. Không được sớm hơn 1000, 5000 hoặc 10000 ms tương ứng. Ghi độ trễ thực tế. Mỗi lần chết tối đa một xác nhận và một lần ghi nợ. Lặp qua nhiều lần chết độc lập, không thêm hạn mức ngày hay số lần.
6. Kiểm tra thiếu ngọc, đổi về thường trong khi chờ, mất kết nối trước xác nhận và sau xác nhận trước phản hồi. Dùng chức năng kiểm thử phiên được phép. Không gửi tiếp hoặc thử lại giao dịch chưa đối soát. Kiểm tra tab còn lại vẫn độc lập. Nếu thiếu ngọc hoặc chưa rõ chủ điều khiển, không chi.
7. Với ModAutoTrade và ModAutoTradeV3 riêng, đối chiếu thú, hàng, chặng và hướng di chuyển sau khi sống. Chỉ tiếp tục sau khi game xác nhận còn đúng thú và chuyến. Nếu thiếu thú hoặc mất hành trình, dừng và ghi nhận, không mua hoặc bắt đầu lại. Kiểm tra ModAutoFarm không xử lý cùng lần chết. Xác minh hồi sinh thường vẫn như bản nền. Hoãn về làng.

| Lựa chọn | db_hs | db_hs_sec | cfg_trade_gem_revive | cfg_trade_village |
|---|---|---|---|---|
| Ngọc 1 | 0 | 1 | GEM_1 | 0 |
| Ngọc 5 | 1 | 5 | GEM_5 | 0 |
| Ngọc 10 | 2 | 10 | GEM_10 | 0 |
| Thường 1, 5, 10 | 0, 1, 2 tương ứng | 1, 5, 10 | LEGACY | 0 |

Ghi từng ca theo mẫu sau. Dùng mã đối chiếu nội bộ đã ẩn danh. Chỉ ký đạt khi có bằng chứng cho cả hai đầu và không còn ca bị chặn.

```text
UTC | ca | tab/phiên | chủ | 4 khóa gửi/nhận | lần chết | ms chờ | giá | khả dụng trước/sau | hiển thị trước/sau | số xác nhận/ghi nợ | phản hồi | HP | thú/hàng/chặng trước và sau | bằng chứng | kết quả
```

## Bốn phần cần nhà phát triển Client cung cấp trước khi tích hợp

Đã đối chiếu trực tiếp từng tệp class dùng để phân tích với Runtime.dat của bản nền. Tiền tố SHA-256 lần lượt là LoginCodec 417fafb0a1bb4790, TradeSupport da74b8ce4715e636, TradeEscort 8f86d7ddba5f1f4a, ModAutoTrade 098a2216aabd127f và ModAutoTradeV3 8825c16a9cbfd24d. Các kết luận sau dựa trên mã tĩnh.

1. **Cửa sổ**. Cần mã nguồn hoặc API tạo cửa sổ Đi Buôn ở C.b tại hai RVA trong bảng trên, cho phép truy cập a.d sau khi nạp modernTrade và trước đăng ký Event_0. Nơi tạo a.d khác ở D.S dùng _farmMods và feature 0 nên không dùng cho tính năng 9. Trong kho chỉ Program.cs của FormCheck gọi BindTradeForm.
2. **Phiên**. Cần sự kiện đăng nhập thành công, thoát, đổi nhân vật, kết nối lại và sự kiện áp dụng cấu hình có định danh tab, nhân vật, thế hệ phiên và thứ tự bản cập nhật. LoginCodec.frame xóa current với MODS_BOOT và MODS nhưng MODS_SCOPED chỉ ghi đè từng khóa. Do đó cùng giá trị trong current không chứng minh cấu hình mới. Bộ đọc vẫn phân tích được lựa chọn ngoại tuyến, nhưng khi đọc phiên sẽ trả mode chưa xác định cho mọi lựa chọn Ngọc chưa có nguồn xác thực, kể cả lần đăng nhập đầu. Chưa có callback cấp quyền này. Không xóa current dùng chung. Cần loại cập nhật muộn cả ở pendingSessionPayloads và sau LoginCodec.
3. **Số dư và giao dịch**. TradeSupport.balance() dùng lIllIii1il11lIil để tính chênh lệch chuyến buôn. Trường này khác I1lIl1l11lilIll111I11IIiIi dùng hiển thị ngọc. Chưa có căn cứ dùng một trong hai làm số dư được chi. Cần API số dư khả dụng, sự kiện cập nhật, giá và điều kiện của lần hồi sinh, bảo đảm thao tác mở chưa ghi nợ, callback xác nhận và tra cứu kết quả theo giao dịch như bước 3. Không suy diễn giá cố định từ ảnh.
4. **Giữ chuyến**. Cần điểm tạm dừng trước TradeSupport.beforeTick() trong vòng chạy V3, điểm tương ứng của ModAutoTrade và điều phối độc quyền với ModAutoFarm. beforeTick gọi TradeEscort.replacementTick trước beforeTravel và beforeSale. Không gọi các hàm này để thăm dò. ModAutoTrade.llIIilIiiiIl1lII11() tìm ứng viên theo khoảng cách và có thể ghi hoặc xóa mã thú ill111lIli1ll1Ii1i11iIilli. TradeSupport.success, saleEnded và lost có thể kết thúc sổ chuyến. Cần API chỉ đọc cho chủ thú, mã thú, mã chuyến, hàng và đích tiếp theo, cùng thao tác tiếp tục không thay thú. tradeV3Phase chỉ đọc lI1i1ll1iIIlll1IIiii như TradeSupport.phase(), trả -1 nếu không quan sát được V3. Hai chuyến có thể cùng phase. Không dùng riêng giá trị này để tiếp tục chuyến.
