# Tích hợp trạng thái trên Brand Key V7.20

Bắt đầu từ 082cbf0bafd956487abf36c9b6642b2432057791. Chỉ đọc trên bản nền
726f2e9c0f5ae03c07e919b0c752a535b92f6d6bd77afa30b5fdcdf0d49f224e.
Chưa sửa DLL hoặc Runtime.dat. Không dùng kết quả ngoại tuyến để xác nhận chi ngọc.

## Dữ liệu ở phía Java

Các tên rút gọn của lớp game dưới đây nằm trong gói
`IIlIiIliiiillIi1lilii1lill1I`. Tên có thể thay đổi giữa các bản build.

| Trường | Nguồn và giới hạn |
|---|---|
| owner | Chỉ ghi TRADE_V3 khi cờ V3 bật, cờ cũ tắt và V3 đang giữ đúng quyền điều khiển di_buon còn hạn của bộ lập lịch. Các trường hợp còn lại trả NONE. Chưa có bằng chứng để gán TRADE chỉ từ cờ của lớp cũ. |
| tradeV3LeaseId | Số thứ tự cấp quyền cục bộ. Giá trị 0 nghĩa là chưa xác minh. Đổi quyền làm mất hiệu lực mẫu thú cũ. Số này không xác định chuyến hay giao dịch. |
| enabled | local.compat.LoginCodec.automationEnabled() kết hợp với quyền điều khiển đã quan sát. Các nhánh trả về sớm vẫn có thể ngăn V3 xử lý. |
| farmRevive, farmReviveDelayMs | Nhánh hồi sinh dùng chung và thời gian cấu hình hiện hành. Không suy ra bộ đếm đã bắt đầu hoặc thao tác đã được thực hiện. |
| connected | i1liII11l1IIi1l11III1.IIlIiIliiiillIi1lilii1lill1I() trả đối tượng phiên. Trong IiillI1IliIilliIll11l1Illli.run(), cờ kết nối bật trước khi tạo socket. Kiểm tra thêm cờ đang kết nối đã tắt và luồng đọc còn sống. Đây là trạng thái cục bộ, không chứng minh đã xác thực với máy chủ. |
| known, dead | Tham chiếu nhân vật trùng local.compat.TaskBridge.self(). Trạng thái 4 và sinh lực không dương mới ghi nhận chết. Khi hai dấu hiệu mâu thuẫn thì chưa xác định. Phải thấy nhân vật sống trước. |
| nowMs, deathId | System.nanoTime() tương đối, số thứ tự tăng theo chuyển tiếp sống sang chết quan sát được. Đổi luồng đọc hoặc nhân vật làm hết hiệu lực bộ đọc. Không dùng số này làm định danh giao dịch máy chủ. |
| mode | Khóa mới đề xuất cfg_trade_gem_revive trong LoginCodec.current, đọc dưới cùng khóa với frame(String). Bản C# phục hồi có bên ghi tùy chọn. Bản nền đang chạy chưa có liên kết phiên. Thời gian cũ không cấp quyền chi ngọc. |
| displayedGems | Số ngọc hiển thị trong Client. |
| gems | -1 khi chưa xác minh được số ngọc có thể chi cho hồi sinh. |

### Ngọc hiển thị và điều kiện sử dụng

Trong core.jar, mod.i1IllilII11ilIlIIIi1llil1lii dùng l1iIiilIIII1I1llilI11Ili() cho dòng “5. Ngọc”. Hàm này đọc trường **long** I1lIl1l11lilIll111I11IIiIi trên nhân vật hiện tại. mod.ModAutoChienTruongRegister cũng đọc trường này khi báo thiếu ngọc. Ngưỡng kiểm tra của Chiến Trường không áp dụng cho hồi sinh. Trong DLL Windows, các trường D.K/A.ngoc, D.l/B.gem, d.y/B.ngoc và e.T/b.gem đều đọc phần tử chỉ số 15 của mảng dữ liệu khi có đủ phần tử. Không dùng chuỗi hiển thị Windows để xác nhận thanh toán.

Đã gọi hàm hiển thị thật khi chưa đăng nhập. Hàm trả chuỗi “0” dù không có nhân vật. Bộ đọc chỉ gắn với phiên có nhân vật và luồng đọc còn hoạt động. Không coi chuỗi “0” là bằng chứng số dư bằng 0. Giá trị âm hoặc hai lần đọc khác nhau trả -1. Hai lần đọc trùng nhau vẫn không bảo đảm số dư mới nhất.

Trong iliI1liil1llii111Ililil.IIlIiIliiiillIi1lilii1lill1I(I1lIl1l11lilIll111I11IIiIi,llI1iiIIill1l111iIiI,byte), một nhánh ghi giá trị int vào trường long này. Chưa xác định sự kiện nào bảo đảm cập nhật sau khi hồi sinh hay số ngọc nào được phép chi. TradeGemHooks chỉ sử dụng gems cho điều kiện thanh toán, không dùng displayedGems.

Tạo BrandKeyStateSource.bind() sau đăng nhập trên luồng Client của từng phiên. Nếu không sẵn sàng thì trả null. Không tái sử dụng khi đăng nhập lại. Không có bộ đếm tĩnh dùng chung. Đây là bộ đọc chẩn đoán. Không để nó thay thế hành vi Farm hay kích hoạt lệnh chi ngọc. Chưa xác minh phiên có dùng chung classloader, khả năng tái sử dụng đối tượng hoặc thứ tự sự kiện tái kết nối.

## Điểm chỉnh WinForms cần mã nguồn hoặc API tương ứng

Tệp Tool Xiang/Tool Xiang.Runtime.dll. RVA chỉ dùng để đối chiếu đúng bản.

- B.c.A(out Label × 5), RVA 0xad444, IL_041a tạo mảng 3 mục cho CboHoiSinhBuon. Ảnh có 7 mục. Chưa xác minh được đường bổ sung mục khi chạy.
- a.d.A(Panel,bool) RVA 0x80024 tạo B.c và nạp loadedOptions qua B.c.A(IDictionary<string,string>) RVA 0xab24c. Cần đọc riêng phương thức trước khi khôi phục nhãn theo giây.
- B.c.A() RVA 0xab95c lấy phần đầu nhãn và TryParse, mặc định 1. IL_0262–02b7 ghi chỉ số 0/1/2 và số giây. Vì vậy Về làng cũng có thể bị mất. a.d.V(string) RVA 0x801e0 nhập từ điển này vào cấu hình. Các hàm gọi gồm a.d.C(), p(), aR(). Cần nguồn xử lý Áp dụng lại, lưu từng nhân vật và gửi tới phiên tương ứng.
- Đã kiểm tra LoginCodec thật với MODS_BOOT, MODS và MODS_SCOPED. Đề xuất GEM_1, GEM_5, GEM_10 cho ba mục Ngọc. Mỗi lần chọn lại một trong bốn mục cũ cần ghi LEGACY rõ ràng vì bản cập nhật từng phần giữ khóa trước đó. LEGACY chỉ tắt Ngọc. Chưa có ánh xạ Về làng độc lập đã xác minh. Chưa kiểm thử lưu trên đĩa hoặc nạp lại Windows.

## Ranh giới kiểm chứng cấu hình

Trong FormCheck, TradeReviveOptions.BindTradeForm bổ sung các mục trên a.d và ghi hai khóa vào string_0 trong Event_0. Đã chạy hàm Áp dụng và C.b.J với dữ liệu ngoại tuyến cho cả bảy lựa chọn. Xem WinForms/README.md.

Trong Client cần điểm đăng ký được hỗ trợ ngay sau khi tạo a.d và trước trình nhận Event_0 của trình quản lý dòng. Qua đọc mã, C.b.A(List<DataGridViewRow>,string,bool) tại RVA 0x118778 gọi C.b.J tại IL_024d trên đường ghép thông thường. Cần kiểm tra tiếp C.b.S(string) tại IL_0458 và A.H.B(List<DataGridViewRow>,string) tại IL_047d với phiên thử để đối chiếu các khóa đến đúng LoginCodec. Chưa chạy đường này hoặc gắn BrandKeyStateSource.bind vào sự kiện đăng nhập và đổi phiên.

## Hộp thoại và hành trình

i1i11I1iil1lIl(int,byte,String,int,int) tạo nút Hồi sinh. Hàm
llil11il1iII1lI(int,int) xử lý nút và hiển thị “Vui lòng chờ.” sau khi
gọi dịch vụ game. Chưa xác minh dịch vụ này có luôn yêu cầu xác nhận trước
khi ghi nợ. Cần hợp đồng hoặc mã nguồn sự kiện trả về cho I11I11lI11liliIli1,
bao gồm liên kết yêu cầu với nhân vật, lần chết và phản hồi thành công hoặc từ chối.
Không gọi thử bằng tài khoản thật.

Cần điểm gọi hợp lệ trong mod.ModAutoTrade và mod.ModAutoTradeV3 tại
l1iIiilIIII1I1llilI11Ili(), bao gồm trường hợp local.compat.TradeSupport.beforeTick()
trả về sớm, và quyền điều phối mod.ModAutoFarm.iIl11ii1ilIilIliI1i().
Cần API trạng thái thú và chặng buôn qua các sự kiện TradeSupport.lost(),
success(), saleEnded() trước khi khẳng định tiếp tục đúng chuyến.

## Phạm vi kiểm tra ban đầu

TradeRevive/check.sh biên dịch bằng ECJ với thư viện Java 8 bản nền và ba JAR thật,
chạy JVM 21. Bài --client-config kiểm tra bind từ chối phiên chưa đăng nhập và
LoginCodec thật xử lý dữ liệu cấu hình thử trong bộ nhớ. Chưa chạy phiên đã đăng
nhập, giao dịch, Proxy, nhiều tab hoặc ứng dụng Windows. Không phát hành V7.21.

## Đối chiếu sâu trên Runtime.dat của bản nền

Đã đọc 776 tệp class trong 14 JAR. SHA-256 Runtime.dat là
`1b914645afbd354af70034962de58598b3a843be36dba301167d13490c1f08a4`.
Các số bên dưới là vị trí bytecode tính từ đầu từng phương thức, chỉ áp dụng cho bản này. Không nhập thuật toán từ scrnp.zip.

### Thứ tự xử lý khi chết

| Vị trí | Quan sát | Tác động |
|---|---|---|
| ModAutoTradeV3.l1iIiilIIII1I1llilI11Ili() | 0 gọi TradeSupport.beforeTick(), 560 mới đọc trạng thái nhân vật. | Chỉ xử lý bên trong nhánh chết của V3 là quá muộn để bảo toàn dữ liệu theo thú. |
| TradeSupport.beforeTick() | 30 gọi replacementTick, 35 gọi beforePlayerTravel. Tùy kết quả có thể bỏ qua beforeTravel tại 50 hoặc beforeSale tại 57. | Phải quan sát trước bước này, kể cả khi hàm trả về sớm. |
| TradeEscort.replacementTick(int) | Ở giai đoạn 2 và 3, có thể gọi kiểm tra thay thú tại 118, thực hiện bước thay tại 168 rồi mới đọc trạng thái nhân vật tại 181. | Có nguy cơ tiến hành thay thú khi nhân vật chết. Chưa quan sát giao dịch thay thú thật. |
| TradeEscort.beforeTravel(int) | Khi thấy trạng thái 4, gọi clearFollow tại 76, xóa routePlayer tại 80 rồi đặt lại dữ liệu di chuyển ngắn. Ở lần nhận lại người dẫn, có thể đặt lại previousMap và returnToMap. | Mất tham chiếu cục bộ chưa chứng minh game đã mất thú. Không khởi động lại chuyến chỉ vì chưa tìm thấy thú. |
| ModAutoTradeV3.l1iIiilIIII1I1llilI11Ili() | Ngoài replacementTick, nhánh chết còn có thể gọi kiểm tra thay thú tại 1066. Sau khi sống, V3 cũng có thể đợi thêm một nhịp. | Chưa có cơ chế được xác minh để tạm dừng cả hai đường rồi trả quyền điều khiển an toàn. |
| ModAutoFarm.iIl11ii1ilIilIliI1i() | Tại 49 đọc thời gian Farm. Trong nhánh dùng vật phẩm, khi thời gian tính từ lần xử lý chết đầu tiên lớn hơn 10.000 và nhỏ hơn 14.000 ms, các vị trí 285 và 289 xóa hai tham chiếu hộp thoại. | Chế độ Ngọc 10 giây có thể gặp xung đột nếu cả hai luồng hoạt động. Không suy ra giao dịch thất bại từ việc mất hộp thoại và không gửi lại. |

### Dữ liệu chỉ đọc

- TradeLedger.sample ghi giai đoạn vào trip tại vị trí 100. Giá trị 2 tương ứng dắt thú về bán, 3 là bán hàng. Chỉ tìm thấy lệnh gán trực tiếp route trong hàm khởi tạo. Không dùng trip, route hoặc version làm mã chuyến duy nhất.
- BrandKeyStateSource đọc các trường theo dõi có sẵn của TradeEscort. Chỉ ghi nhận khi liên kết cùng người dẫn và bản đồ, thú còn hiện diện trong danh sách thực thể, có HP dương, không ở trạng thái chết, mã khớp bộ nhớ đệm của ModAutoTrade và không có tín hiệu đang thay thú. Không gọi hàm tìm thú có thể ghi lại mã thú. Không lưu tên nhân vật hay đối tượng thú trong kết quả.
- State.escort ghi số thực thể cục bộ, bản đồ, khu, giai đoạn và thời điểm lấy mẫu. State.escortBeforeDeath có thể còn hiện diện trong lúc chết và đến lần quan sát lại được thú. Nếu trạng thái không ổn định, đổi người điều khiển, rời giai đoạn, đổi bản đồ hoặc khu, đang thay thú hay đóng phiên, dữ liệu trước đó không được dùng để đối chiếu tiếp. Nếu chết lần nữa khi chưa nhận lại được thú thì không dùng lại mẫu cũ. Giá trị null là chưa đủ bằng chứng.
- Định danh cục bộ có thể được tái sử dụng. Kết quả trùng nhau không chứng minh cùng hàng, cùng chuyến hay còn quyền sở hữu. Không có lệnh mua, thay, gọi thú hoặc tiếp tục tự động trong bộ đọc. Chưa có nơi gọi bộ đọc trong Client đang chạy.
- Trên toàn bộ class đã đọc, chỉ tìm thấy một lệnh putfield trực tiếp cho displayedGems tại vị trí 75 trong phương thức ba tham số của iliI1liil1llii111Ililil nêu trên. Chỉ một nhánh cập nhật cả tiền và ngọc. Không tìm thấy bằng chứng đây là biên nhận hồi sinh. Lớp hộp thoại chung có 61 vị trí gọi hàm khởi tạo trong 23 phương thức. Cần liên kết callback với đúng phiên, lần chết và kết quả từ game. Không dùng văn bản hộp thoại làm quyền chi.

### Kết quả kiểm tra cấu hình

Dùng bốn chuỗi đã lưu từ cửa sổ C# phục hồi, đưa từng chuỗi qua LoginCodec.frame trong JVM ngoại tuyến với cfg_master_auto bật, rồi chuyển phần cấu hình kết quả cho bộ đọc gốc mod.iIililIIl1iIli. Kiểm tra MODS_BOOT, MODS và hai phạm vi buon, autobuon của MODS_SCOPED. ModAutoTrade đọc 1000, 5000, 10000 ms tương ứng với ba lựa chọn Ngọc. Chuyển về 5 giây thường ghi LEGACY và 5000 ms. Nhãn GEM và LEGACY do bộ đọc cấu hình ứng viên nhận biết. Các lớp gốc chỉ chứng minh phần thời gian. Nhánh V3 gốc còn cộng độ trễ ngẫu nhiên 20–99 ms trước khi thực hiện thao tác cũ.

Đã mở rộng đường kiểm tra --winforms có sẵn để đối chiếu tiếp với bộ đọc Java gốc, giới hạn đầu vào ở bốn khóa của bảy bản ghi đã xuất. Chạy lại từ dữ liệu lưu sẵn xác nhận thời gian Farm không đổi. Chưa chứng minh truyền trực tiếp giữa các tiến trình, cập nhật sau đăng nhập, hồi sinh, tiếp tục chuyến hoặc giữ thú trên Windows. Không khởi động game, không gọi giao dịch và không sửa bản nền.

## Quyền điều khiển và hồi sinh dùng chung

Ba bản Runtime.dat trong gói BRAND_KEY_TEST, bản sao lưu và ORIGINAL_CLIENT có cùng SHA-256 nêu trên. Chưa có đối chiếu với bản nâng cấp trên máy Windows. Không dùng mã Auto Dắt Thú của scrnp.zip để thay thế.

1. Trên đường chạy chính của `mod.liliIl1li11l1IIilIlI1l1l.IIIiiiiliIl1Iiiii11()`, các vị trí 1340 và 1667 gọi hai hàm Farm trước khi đến bộ điều phối module tại 1900. Hai hàm này có các điểm gọi hàm hồi sinh chung tại 23, 27 và 165. Mỗi đường có điều kiện riêng. Chưa chứng minh cả hai chạy trong mọi nhịp.
2. Trong V3, tại 524 có bước kiểm tra hoặc xin quyền điều khiển trước khi đọc trạng thái chết tại 560. V3 có thể vẫn bật khi một tác vụ khác đã giành quyền. Bộ đọc so sánh đối tượng `ModAutoTradeV3.IiillI1Ill1IiIll` với `mod.lilIl1i1l1I1Iili.liliIl1li11l1IIilIlI1l1l`, tên di_buon và hạn theo đồng hồ hệ thống. Chỉ đọc các trường và hàm lấy giá trị. Không gọi hàm gia hạn hay dọn quyền hết hạn. Bốn lệnh gán trực tiếp vào cờ cũ `ModAutoTrade.i1iIi1lI1lii1i1lll1iil11` đều gán false.
3. Tại 885, V3 kiểm tra cờ hồi sinh chung của Farm. Nếu bật, V3 bỏ qua nhánh dùng vật phẩm riêng. Khi chiếm quyền, V3 tạm ngừng hoạt động đánh của Farm nhưng không xóa cờ hồi sinh này. Farm đọc cờ tại 10, thời gian tại 49 và chế độ tại 72 trong `iIl11ii1ilIilIliI1i()`. Nhánh vật phẩm có thể đổi chế độ thành 0 tại 130 khi không tìm thấy vật phẩm. Chưa xác định quyền chi ngọc từ chế độ 0.

Chỉ can thiệp vào nhánh chết của V3 sẽ bỏ sót lần xử lý Farm trước đó. Cần điểm điều phối trước khi Farm chọn thao tác hồi sinh trong mọi đường gọi, cùng điểm tạm dừng thay thú trước TradeSupport.beforeTick(). Phải giữ nguyên hành vi ngoài lần chết được xử lý và không được vô hiệu hóa Farm trên toàn bộ phiên.

### Từ cửa sổ C# phục hồi đến bộ đọc Java

Dùng `B.Type398_C.DefaultModSettings` làm đầu vào trên Mono, không dùng dữ liệu tài khoản. Cửa sổ KiemVang đã chạy Áp dụng qua Method2526, Event_0 và Method8142. Dùng Method8139 để bật cfg_master_auto như nhánh bật tự động. Chỉ chuyển các khóa hồi sinh và cờ tự động vào JVM riêng. Đọc kết quả qua LoginCodec.frame và bộ đọc cấu hình gốc với thư viện V7.20. Các hàng dưới đây ghi giá trị cấu hình trước và sau khi lọc bản chờ. Chưa có kết nối liên tiến trình.

| Lựa chọn trên dòng | Nhãn đọc từ MODS | Nhãn đọc lại từ MODS_BOOT đã lọc | Trễ Đi Buôn | Farm |
|---|---|---|---|---|
| 1 giây · Ngọc | GEM_1 | LEGACY | 1000 ms | ITEM, 1000 ms |
| 5 giây · Ngọc | GEM_5 | LEGACY | 5000 ms | ITEM, 1000 ms |
| 10 giây · Ngọc | GEM_10 | LEGACY | 10000 ms | ITEM, 1000 ms |
| 5 giây thường | LEGACY | LEGACY | 5000 ms | ITEM, 1000 ms |

Nhãn Ngọc do mã ứng viên đọc. V7.20 nhận thời gian gốc. Các giá trị `revive=1` và `cfg_revive=1` từ cấu hình mặc định vẫn còn sau khi ghép. Khi chuyển cả bốn khóa Đi Buôn qua hai phạm vi buon và autobuon trên cấu hình này, Farm cũng vẫn ở ITEM. Mốc 1000 ms là kết quả của JVM mới khi không có cfg_revive_seconds. Cần đo lại theo từng phiên. Nguy cơ xung đột có thể xuất hiện ngay từ giây đầu.

Trong mã nguồn C# riêng có bật TRADE_REVIVE_OPTIONS, đường Method8245 → Method497 → Method584 → Method336 giữ cấu hình trên dòng. Method336 chỉ chuyển nhãn Ngọc nguyên vẹn qua đường trực tiếp khi dòng, phiên và Client khớp duy nhất ở ba bảng ánh xạ. Hai nhánh dự phòng, kể cả nhánh so tên Account trong cùng bảng, dùng LEGACY. Method338 nhận bản đã lọc. Hai nơi đọc cấu hình chờ cũng lọc trước khi gửi. Không thay dữ liệu đăng nhập hay lựa chọn lưu trên dòng. Kiểm tra IL xác nhận hai lệnh gọi bộ lọc và một điểm kiểm tra ánh xạ trong bản bật tùy chọn. Bản tắt không có các lệnh gọi đó.

Hai cấu hình x86 của project riêng biên dịch thành công, mỗi cấu hình có 1.147 cảnh báo. Java biên dịch với thư viện Java 8, class version 52. Chưa kiểm tra trên Windows. Kiểm tra ánh xạ tại lúc xếp hàng chưa bảo đảm ánh xạ còn đúng khi nhận. Cần đối chiếu tại phiên Java đã đăng nhập, kể cả trường hợp đổi tab hoặc kết nối lại trong lúc gửi. Chưa cho phép chi, chưa có callback giao dịch và chưa xác minh tiếp tục chuyến.

### JAR quan sát nội bộ

TradeSupport.patch áp dụng vào nguồn TradeSupport.java phục hồi của core.jar. Biên dịch cùng TradeRevive/src. ModAutoTradeV3 gọi TradeSupport.beforeTick ngay đầu nhịp. Phần bổ sung chạy trước sample và replacementTick, không trả lệnh cho game. Nó đọc trạng thái bằng currentWithoutWallet, ghi ra stdout với tiền tố [TOAN-GEM] khi quan sát lần chết, hết thời gian theo nhãn cấu hình Ngọc, nhận ra hộp thoại gốc có giá 2 ngọc hoặc thấy sống lại. Khi cấu hình là LEGACY không suy ra chế độ Ngọc từ số giây. Không gắn quyền thanh toán cho nhãn cấu hình.

Chỉ thử trong môi trường phát triển cho phép nạp core.jar và có một phiên mỗi bộ nạp lớp. Chưa kiểm chứng nhiều tab dùng chung JVM, chưa kiểm chứng bản dịch ngược tương đương với TradeSupport gốc. Không cài đè vào bản đang chạy. Chưa đóng gói Runtime.dat, chưa thử đăng nhập Windows, chưa tự mở hoặc xác nhận hộp thoại. Hành vi Farm và thay thú nguyên bản vẫn có thể diễn ra.

### Đối chiếu nút gốc trong bản thử AppManager

Hai ảnh thử thủ công xác nhận hộp thoại hỏi 2 ngọc có thể xuất hiện với các thông báo nền khác nhau. Không dùng thông báo nền hoặc số dư để quyết định. Tham số gems cũ được giữ để tương thích và bị bỏ qua khi điều phối. Các yêu cầu cũ về đọc số dư trước khi hồi sinh trong tài liệu này đã được thay thế. Game quyết định điều kiện thanh toán.

Trong V7.20, hàm tạo nhân vật gán nút Hồi sinh tại 103. Nhánh chết gắn nút vào màn hình tại 1341 hoặc 1389, tùy bố cục. ToanGemDialogBinding.hasReviveButton kiểm tra màn hình hiện hành, đúng đối tượng nhân vật, trạng thái chết, HP, nút, nhãn, lệnh 1 và chủ callback. Không gọi hàm tạo màn hình. Không coi việc quan sát nút là bằng chứng nút đã được bấm.

TradeSupport.beforeTick ghi NATIVE_BUTTON, DELAY, DIALOG và CLOSED cho lựa chọn Ngọc. CLOSED không xác nhận thành công. Không gửi lại. Chỉ ghi ALIVE sau khi thấy nhân vật sống. Bộ đọc từ chối cấp quyền chi dựa riêng vào LoginCodec.current. Cần chứng minh thao tác mở không ghi nợ trực tiếp, phân biệt phản hồi cũ sau đổi phiên và điều phối với nhánh hồi sinh chung của Farm trước khi cho phép tự động. Chưa thay ModAutoFarm, ModAutoTradeV3 hay Auto Dắt Thú.

Đã kiểm tra 20 lớp và nạp Runtime.dat thử qua Launcher.jar gốc, đối chiếu 8 bản ghi cấu hình AppManager đã xuất trên hai bộ nạp tách biệt. Chưa nghiệm thu Windows hoặc gọi giao dịch thật.

### Thử phối hợp với hồi sinh Farm

Bản thử riêng giữ thao tác Hồi sinh và OK cho người kiểm tra. Không tự chi ngọc. Chọn 1, 5 hoặc 10 giây · Ngọc, áp dụng trực tiếp sau đăng nhập lúc V3 đang dắt thú và nhân vật còn sống. Cấu hình chờ khi kết nối lại có thể đã được đổi về LEGACY. Khi thử, dùng tài khoản được phép, tắt mua thú tự động, kiểm tra vật phẩm trước và sau và chờ qua mốc 14 giây. Thử mở hộp thoại bằng tay và chọn Hủy. Nếu nhánh cũ vẫn hoạt động, dừng thử. Ghi riêng kết quả ca thường khi đổi lại chế độ lúc đang sống.

Trong bản dựng riêng, FarmGuard.java dùng Java 17 và ASM 9.7.1 tại bước dựng. Hai đối số là tệp ModAutoFarm.class trích từ bản nền và đường dẫn đầu ra mới. Chỉ nhận đúng SHA-256 lớp đã đối chiếu. Hàm iIl11ii1ilIilIliI1i dùng thêm kết quả TradeSupport.holdItemRevive tại điều kiện đặt lại bộ đếm gốc. 177 phương thức còn lại có cùng mã lệnh. TradeSupport.beforeTick trả về sớm khi đang giữ nhánh này, trước xử lý thay thú và hồi sinh cũ của V3. Giữ nguyên JAR mod-auto-dibuon. Không gọi callback trả phí.

Chỉ giữ khi đã thấy sống với lựa chọn tương ứng trên cùng phiên, V3 có quyền điều khiển và sau đó thấy chết. Qua thời gian chờ dài, quyền có thể hết hạn. Khi chưa có chủ khác, tiếp tục giữ trong lần chết đã nhận. Khi chưa đủ điều kiện, cấu hình thay đổi hoặc mất liên kết, đường cũ có thể vẫn hoạt động. Chưa kiểm chứng nhánh giữ trong game, chuyển tab, cấp lại quyền, giữ thú hoặc tiếp tục đúng chuyến. Loader gốc đã nạp bản thử và chạy hàm Farm khi chưa đăng nhập qua 8 lần áp dụng cấu hình ngoại tuyến. Không suy ra kết quả khi nhân vật đang chết.

### Mốc phát hiện chết và cấu hình trong phiên

ConfigReceipt.java dùng ASM 9.7.1 ở bước dựng với Java 17. Đầu vào là LoginCodec.class gốc có SHA-256 cố định trong mã. Đầu ra là tệp mới trong thư mục dựng, đưa vào core.jar cùng BrandKeyStateSource và TradeSupport đã áp dụng bản thay đổi. Giữ nguyên giá trị trả về của frame. Trong khóa sẵn có của codec, chỉ đánh dấu khi đã ghép cấu hình bật tự động, có đúng một lần mỗi khóa db_hs, db_hs_sec, cfg_trade_gem_revive và cfg_trade_village. Không giữ nội dung khung hay dữ liệu tài khoản. Cấu hình khởi động, lựa chọn thường, cập nhật thời gian riêng lẻ hoặc khóa trùng không cấp dấu mới.

Bộ đọc cần thấy dấu mới sau bind và một lần quan sát sống với V3 đang giữ quyền. Vì vậy hãy áp dụng sau khi đã đăng nhập và V3 hoạt động. Dấu này chỉ dùng điều phối vật phẩm. Không chứng minh người dùng vừa bấm Áp dụng, vì AppManager có thể gửi lại cả cấu hình. Nếu thiếu điều kiện, nhánh cũ có thể xử lý. Khi bắt đầu giữ vật phẩm ở Farm, bộ đọc lưu đồng hồ đơn điệu ngay lúc đó. V3 lấy mốc sớm hơn giữa lần giữ này và lúc nó quan sát chết. Đổi lựa chọn khi đang chết không đặt lại thời gian chờ. Chưa gọi Hồi sinh hay OK.

Đã nạp qua Launcher.jar gốc với hai bộ nạp, kiểm tra tám bản ghi áp dụng và khởi động. Đã dùng lại các khóa từ cửa sổ phục hồi qua buon và autobuon cho cả ba mức. Bản đầy đủ nhận dấu, bản chỉ có thời gian hoặc lặp khóa thời gian mất dấu. Chưa thử khi chết trong game, chưa kiểm chứng thời gian phản hồi hoặc hành trình trên Windows. SHA-256 của Runtime.dat dựng nội bộ là 52bf0194eef461fab079536363778a179628b0a87e8479f04f5f2f84e69115dc. Gói thử cũ vẫn giữ nguyên.

### GemAuto TEST riêng cho V3

Bản thử bật thao tác có thể chi 2 ngọc thật mỗi lần chết, không giới hạn tổng số lần. Áp dụng lại cấu hình Ngọc khi đã đăng nhập và còn sống. Khi V3 đang dắt thú hoặc bán hàng, TradeSupport.beforeTick gọi reviveTick. Thời gian chờ tính từ lúc Farm hoặc V3 ghi nhận chết. Tool gọi nút gốc một lần rồi chỉ chọn OK trên hộp thoại 2 ngọc khớp trong vòng 15 giây. Không đọc ví. Không thao tác tay đồng thời vì Client không cung cấp mã giao dịch để phân biệt hai hộp thoại giống nhau.

Sau khi sống lại, chỉ trả quyền cho V3 trong phiên đang theo dõi khi còn đúng đối tượng thú, bản đồ, khu và giai đoạn. Nếu game tạo lại đối tượng, có thể phải dừng Auto và kiểm tra thủ công. Tắt tự mua thú trong lúc thử. Chưa xác minh mã chuyến phía máy chủ, Windows hay giao dịch thật.

Đã kiểm tra nạp lớp Java 8, ba mức thời gian và CRC 204 tệp. SHA-256 của TOAN_GemAuto_TEST.zip là bfb41dabfb1f4813b2e38a4825d0c7108b00110621565672b89441493fccc5a3.

### GemRetry TEST trên BossRun 5703238

Bản này thay quy tắc một lần OK cho mỗi lần chết của GemAuto trong đường chạy V3. Khi còn sống và đã đăng nhập, chọn Ngọc và áp dụng lại trên đúng dòng. Lần đầu vẫn theo 1, 5 hoặc 10 giây. Sau khi gọi OK trên hộp thoại 2 ngọc, V3 tiếp tục giữ quyền điều khiển và chờ 5 giây. Nếu nhân vật vẫn chết, HP đúng 0, hộp thoại đã đóng và nút gốc sẵn sàng thì mở lại. Mỗi vòng cần kiểm tra lại phiên, cấu hình, trạng thái Auto, quyền V3, thú và chuyến. Không bấm lại trên hộp thoại còn mở. Nếu chưa có hộp thoại sau 5 giây, thử mở lại khi đủ điều kiện. Dừng khi mất ngữ cảnh hoặc thấy hộp thoại sai. Khi sống, giữ nguyên bước kiểm tra thú trước khi trả quyền cho V3.

Không đọc số ngọc hoặc suy luận từ thông báo mạng. Một lần chết có thể phát sinh nhiều giao dịch 2 ngọc do phản hồi chậm. Không có hạn mức số lần hoặc tổng chi. Dừng Auto nếu cần ngắt. Không bấm tay đồng thời.

Trong %USERPROFILE%/TOAN-Revive.log, đối chiếu các dòng cùng mã tab. OK_CALLED chỉ có nghĩa đã gọi OK. RETRY_DEAD_HP0 ghi nhận đủ điều kiện thử lại sau OK. RETRY_NO_DIALOG là thử mở lại do chưa thấy hộp thoại. ALIVE là đã quan sát nhân vật sống.

Đã kiểm tra ngoại tuyến qua Launcher.jar với Java 8 bytecode và đối tượng giao diện của Client. Đã thử điều kiện tại 4999 và 5000 ms, HP dương, hết trạng thái chết, còn hộp thoại và mất yêu cầu mở. Chưa nghiệm thu máy chủ, trừ ngọc, giữ thú và đi tiếp trên Windows. Trong Runtime.dat chỉ thay lớp local/compat/BrandKeyStateSource.class của core.jar và cập nhật runtime.manifest.

SHA-256 TOAN_GemRetry_TEST_AES.zip
`1a44439c17dd26fa083d1662c398cbe8507b3926700b2c156254949002336603`

### GemTime TEST trên GemRetry 13a73f2

Trong Đi Buôn, mở Hồi sinh → Tùy chỉnh · Ngọc…, nhập số nguyên từ 1 đến 999 giây và chọn Chọn. Giá trị ban đầu là 7 giây. Hủy giữ lựa chọn trước. Áp dụng lại trên đúng dòng sau khi đăng nhập, khi nhân vật còn sống và V3 hoạt động. Mốc này chỉ quyết định lần mở đầu tiên từ khi phát hiện chết. Game quyết định lúc thực sự hồi sinh. Vẫn thử lại sau 5 giây nếu còn chết và HP bằng 0, có thể tốn thêm ngọc. Trong TOAN-Revive.log tìm ARMED_GEM_7, WAIT_GEM_7 và OPEN_CALLED khi chọn 7 giây.

Bản vá WinForms/GemTime.patch áp dụng bằng git apply trong Project riêng của BossRun. Không thay đổi ba lựa chọn vật phẩm. Đặt db_hs=0 cho số giây tùy chỉnh ngoài bộ cũ, giữ db_hs=1 và 2 cho 5 và 10 giây. JAR kiểm tra db_hs_sec và cfg_trade_gem_revive=GEM_N khớp chính xác theo phiên, với cfg_trade_village=0. Khi chọn lại vật phẩm, chế độ phải về LEGACY. Không dùng thời gian vật phẩm của ModAutoTrade để tính thời gian Ngọc.

Kiểm tra Mono với điều khiển WinForms thực, chọn và hủy hộp thoại, áp dụng, mở lại và chuyển về vật phẩm. Qua Launcher.jar đã nạp Runtime.dat, thử thời điểm trước hạn 1 ms và đúng hạn cho 1, 5, 7, 8, 10, 12 và 999 giây, kiểm tra các gói cấu hình thiếu, sai và hai bộ nạp lớp. Chưa nghiệm thu trên Windows với máy chủ game.

SHA-256 TOAN_GemTime_TEST_AES.zip
`a489cb3c20c294ef081e68a484bf2859ae1b75c9982124fc10248c16ffde16ca`
