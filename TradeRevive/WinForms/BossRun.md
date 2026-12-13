# BossRun TEST trên Direct8

Khi chỉ chọn Săn Boss, bộ lập lịch của cửa sổ Farm có thể không chọn được tác vụ. Trong Direct8, Method8205 khi đó trả cấu hình chờ với cfg_master_auto=0 dù cfg_boss_active=1. Bản sửa ghi nhận autoboss cho nhánh đang chạy khi không có tác vụ và giữ các công tắc tác vụ khác ở trạng thái chờ. Không đổi nhánh dừng Method8206, kiểm tra quyền, giới hạn tác vụ hay ưu tiên lịch có sẵn.

## Áp dụng trên mã phục hồi riêng

Chỉ dùng BossRun.patch tại thư mục Project của Direct8 nếu SHA-256 của Runtime/C/Type707_b.cs là
`a352a6813ae7d3a86686080d29944afec0f39a5d902ce91407ac717249f753e5`.
Bản vá không kèm mã gốc. Dùng git apply --unidiff-zero với tệp vá. Sau khi áp dụng, SHA-256 của tệp nguồn phải là
`3d0627c7ecc445f2b03605842ccf30606cdaf74a4c5de0b2416c4000755e23f5`.
Biên dịch bằng `dotnet msbuild BuildPair.proj -restore -p:TradeReviveOptions=true`.

## Kiểm tra ngoại tuyến

Đã dùng các hàm xử lý dòng WinForms trên Mono với cấu hình đầu vào có sẵn và chuyển kết quả vào LoginCodec, bộ đọc cấu hình Java và BossZones.beforeTick của Runtime.dat. Khi chỉ bật Boss, Direct8 xuất master=0 ở cả bật, áp dụng lại và bật lại. Bản sửa xuất 1 và Java cho qua cả ba lần. Khi dừng, áp dụng lúc dừng, chọn dòng khác đang tắt và bỏ chọn Boss mà không bật việc khác, Java chặn vòng lặp. Lúc tắt Auto, Java có thể còn giữ cờ active trong bộ nhớ. Khi chuyển sang Farm và bỏ chọn Boss, Java nhận master=1, active=false.

## Nghiệm thu Windows còn thiếu

Giải nén mới. Chọn đúng một dòng có quyền Săn Boss, chọn nhân vật chính, Boss và khu hợp lệ. Để các tác vụ khác tắt. Áp dụng lại và bật Auto của dòng đó nếu đang tắt. Kiểm tra từ map 19 tới map 1 và đọc lịch Doubar. Thử dừng, áp dụng khi dừng rồi bật lại, xác nhận tab khác không đổi. Chưa kiểm tra đăng nhập, giao tiếp trực tiếp giữa hai tiến trình hay di chuyển trong game.

SHA-256 của Tool Xiang.Runtime.dll trong gói TEST
`94a5ae3781a7c7eb564edac8d732b5d10118813b0bdbdc7f0adc5a2eaf77750b`

SHA-256 của TOAN_BossRun_TEST_AES.zip
`c97eb7b84b0efe39fb13438e5d5fc3c5b2db5ea0cd3d2420bef20d96f019e5de`
