# Chỉ đường và hướng dẫn nhiệm vụ · 1.6

## Giao diện

- HUD có tên, mục tiêu tương tác, khu vực, mốc và khoảng cách chặng hiện tại. Bản đầy đủ có minimap, dấu waypoint, dấu gần mục tiêu và mũi tên mép màn hình. Bản tối giản có mục tiêu và hướng đi cơ bản. Mục **Tắt** ẩn lớp chỉ đường. Nhấn G để bật nhanh, N mở bản đồ thế giới, R chọn nhiệm vụ trong sổ, Esc mở cài đặt chỉ đường.
- Bản đồ thế giới có tuyến qua các cổng và chú giải vùng đã ghé, vùng đi được và vùng còn khóa. Tên khu vực chưa biết được ẩn. Không hiện vị trí kho khi người chơi chưa thổi sáo và phát hiện dấu tại khu vực.
- Phân loại NPC, giao đấu, thu thập, khám phá, cổng và trả nhiệm vụ bằng rune/hình gốc như thư, kiếm, hòm, bùa, chìa và ấn. Mũi tên dùng sprite arrow. Màu vàng là mục tiêu chính, xanh ngọc là việc phụ.
- Developer Mode có tab **Chỉ đường**, đổi việc theo dõi, tái tạo từng mốc chính và dịch tới mục tiêu. Bật đường A*, xem các waypoint, lý do cổng khóa, danh sách cổng trong vùng và điều kiện tìm đường. Lớp ô va chạm dùng cùng dữ liệu va chạm của renderer.

## Luồng và thuật toán

| Mô-đun | Vai trò |
|---|---|
| QuestTracker | Biến cờ và trạng thái quest hiện hữu thành mục tiêu đang làm. Theo dõi 23 mốc chính và sáu việc phụ. Query địch còn sống trên bản đồ đang chơi. |
| WorldGraph | Cạnh có hướng là cổng. Duyệt BFS theo từng vùng liên thông trên bản đồ và điểm đến của cổng. Xét cả cổng nội vùng, đường tắt, điều kiện từ QuestController, đảo địa hình và lối vào. |
| NavGrid | Tiền tính lưới 4 pixel với bán kính 4 theo WorldMap.passable. A* bốn hướng với khoảng cách Manhattan. Lược bớt các điểm gãy bằng cách kiểm tra đoạn ngang/chéo mỗi 2 pixel. |
| NavigationSystem | Khi khác bản đồ, lộ trình trước hết kết thúc trong tầm tương tác của cổng kế tiếp. Tự lập lại sau khi sang vùng mới. Nếu việc phụ bị chặn, thử dẫn tới điều kiện của cổng trước, sau đó tới bước chính khả dụng và giải thích nguyên nhân. |
| NavigationRenderer, WorldMapView | Dựng dấu tại camera, minimap pixel và sơ đồ thế giới. |
| Progress, SaveStore | Thêm thuộc tính nhiệm vụ theo dõi và revision. Tệp Java 1.5 thiếu thuộc tính mới sẽ theo nhiệm vụ chính. |

Lưới tạo một lần mỗi bản đồ khi đọc Content. Hướng dẫn được làm mới ngay khi đổi mục tiêu, cờ, bản đồ hay tiến độ đèn. Với chuyển động thông thường, kiểm tra lại tối đa mỗi khoảng 145 ms và chỉ lập tuyến khi di chuyển đủ 7 px hoặc mục tiêu đã đổi. Công cụ không điều khiển nhân vật. Tuyến xuyên bản đồ ưu tiên ít lượt qua cổng. Khoảng cách HUD lấy theo chặng địa phương, chưa cộng các bản đồ ở sau cổng.

## Kiểm thử đã chạy

- Duyệt đủ 23 mốc chính. Dùng cổng thật, cờ mở khóa, hội thoại, đèn, hai chứng cứ, phán quyết niêm hồ sơ và đưa hồ sơ nhận Cúp Sáu Dấu. Boss trong bài tuyến đường dùng fixture để cô lập kiểm tra tiến trình. Bài hồi quy riêng vẫn dùng input bình thường để thắng Ông Tre.
- Sáu nhánh phụ gồm hỏi và quan sát cho Cô Diều, hai lượt thu/trả kỷ vật, chốt cầu, hai điểm câu cá, hai mạch quặng. Cổng chưa mở sẽ dẫn về điều kiện chính. Đường tắt được chọn khi mở; đóng lại sẽ chuyển đường.
- Kiểm tra mục tiêu di chuyển hoặc biến mất, teleport lab, lưới không liên thông, mốc kích hoạt qua hội thoại, lưu tải lựa chọn và giải mã ảnh thật của minimap, bản đồ. 2.200 lượt làm mới ở vị trí đứng yên không gọi lại tìm đường. Ảnh Java2D ở verification/.
- Hồi quy phím E kết thúc hội thoại bà Mây. Phím E đóng trang cuối không chuyển tiếp thành lệnh tương tác mới. WASD và đánh kiếm nhận lại ngay ở tick chơi tiếp.
- Chạy bằng OpenJDK 21 với bộ test Java trực tiếp. Xác nhận JAR tải được registry. Môi trường hiện tại headless, chưa xác nhận thao tác cửa sổ Swing trên Windows.

Chướng ngại di động như quái không được tính là tường. Chỉ dẫn cố ý ngừng xác định tọa độ khi đang tìm một bí mật chưa lộ. Sân Tập Tam Tộc không có cổng nối chiến dịch, vì vậy khi no-clip hoặc ở sân tập, công cụ sẽ báo không có tuyến khi phù hợp.
