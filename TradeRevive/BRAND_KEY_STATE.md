# Tích hợp trạng thái trên Brand Key V7.20

Bắt đầu từ 082cbf0bafd956487abf36c9b6642b2432057791. Chỉ đọc trên bản nền
726f2e9c0f5ae03c07e919b0c752a535b92f6d6bd77afa30b5fdcdf0d49f224e.
Chưa sửa DLL hoặc Runtime.dat. Không dùng kết quả ngoại tuyến để xác nhận chi ngọc.

## Dữ liệu ở phía Java

Các tên rút gọn của lớp game dưới đây nằm trong gói
`IIlIiIliiiillIi1lilii1lill1I`. Tên có thể thay đổi giữa các bản build.

| Trường | Nguồn và giới hạn |
|---|---|
| owner | Cờ riêng i1iIi1lI1lii1i1lll1iil11 trong mod.ModAutoTrade và cờ IIlIiIliiiillIi1lilii1lill1I trong mod.ModAutoTradeV3. Cả hai bật thì chưa xác định. Không suy diễn từ ModAutoTrade.llil11il1iII1lI() vì hàm này trả cờ V3. Cần xác minh bộ lập lịch thực sự chọn luồng nào. |
| enabled | local.compat.LoginCodec.automationEnabled() kết hợp với đúng một cờ Buôn. Chưa chứng minh các điều kiện khác trong tick đã cho phép chạy. |
| connected | i1liII11l1IIi1l11III1.IIlIiIliiiillIi1lilii1lill1I() trả đối tượng phiên. Trong IiillI1IliIilliIll11l1Illli.run(), cờ kết nối bật trước khi tạo socket. Kiểm tra thêm cờ đang kết nối đã tắt và luồng đọc còn sống. Đây là trạng thái cục bộ, không chứng minh đã xác thực với máy chủ. |
| known, dead | Tham chiếu nhân vật trùng local.compat.TaskBridge.self(). Trạng thái 4 và sinh lực không dương mới ghi nhận chết. Khi hai dấu hiệu mâu thuẫn thì chưa xác định. Phải thấy nhân vật sống trước. |
| nowMs, deathId | System.nanoTime() tương đối, số thứ tự tăng theo chuyển tiếp sống sang chết quan sát được. Đổi luồng đọc hoặc nhân vật làm hết hiệu lực bộ đọc. Không dùng số này làm định danh giao dịch máy chủ. |
| mode | Khóa mới đề xuất cfg_trade_gem_revive trong LoginCodec.current, đọc dưới cùng khóa với frame(String). Chưa có bên ghi Windows. Thời gian cũ không cấp quyền chi ngọc. |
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

## Phạm vi đã chạy

TradeRevive/check.sh biên dịch bằng ECJ với thư viện Java 8 bản nền và ba JAR thật,
chạy JVM 21. Bài --client-config kiểm tra bind từ chối phiên chưa đăng nhập và
LoginCodec thật xử lý dữ liệu cấu hình thử trong bộ nhớ. Chưa chạy phiên đã đăng
nhập, giao dịch, Proxy, nhiều tab hoặc ứng dụng Windows. Không phát hành V7.21.
