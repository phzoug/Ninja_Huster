# 1.7 · Điều khiển, giao diện pixel và boss

## Phân biệt lỗi

Lượt mô phỏng đi bộ tới bà Mây, giữ WASD qua hội thoại, nhận mật thư, di chuyển và tấn công tiếp đã qua. Chưa tái hiện được hiện tượng cửa sổ Windows treo toàn bộ ngay sau hội thoại mở đầu. Bản 1.6 có hai lỗi vòng đời có thể kiểm tra độc lập: thoại rỗng làm giao diện đọc trang không tồn tại và dịch chuyển trong cùng bản đồ trả Mode về PLAY nhưng giữ thoại cùng callback cũ. Ngoài ra, tick tương tác với cổng từng tiếp tục chạy với input của vùng vừa rời. Bản mới kết thúc tick ở ranh giới chuyển cảnh.

| Mã nguồn | Thay đổi |
|---|---|
| GameSession, InputState, GameWindow | Kết thúc thoại xóa quyền sở hữu và tham chiếu callback trước khi thực thi. Hủy hoặc chuyển vùng loại callback. Giữ phím di chuyển hợp lệ, xóa lần nhấn tương tác/chuột đã xử lý. |
| UiGate | Khóa theo chủ sở hữu. Menu, bản đồ, túi đồ, cài đặt và cửa hàng chỉ nhả khóa của chính chúng. |
| SessionTrace, DeveloperLab | Focus, chủ sở hữu input, trạng thái thoại, tốc độ, tick bị chặn, thời gian đứng yên của boss, cooldown, đích và đường tái định vị. Nhật ký giới hạn, xuất báo cáo và full stack trace khi vòng cập nhật/dựng bị lỗi. |
| Main, Assets, GameCanvas | Nạp ảnh một lần trước khi khởi động UI, giữ cache font, dừng mô phỏng có ghi log khi lỗi. Java Sound phát riêng luồng. |
| Enemy, BossTactics, BossPatterns, WorldRenderer | Tính vị trí bằng bán kính boss, nhịp chọn góc giới hạn, kỹ năng có hồi chiêu riêng. Cố định điểm ngắm và pha từ đầu báo đòn. Tái sử dụng dữ liệu đạn/vùng ảnh hưởng để vẽ cảnh báo. |
| Combat | Vùng báo đòn của boss bị đánh bại không còn tác dụng sau khi đã bị purge, kể cả trong snapshot tick đang xử lý. |

## Giao diện

Tham chiếu trực tiếp CSS/markup của các bản HTML trong dự án. Dùng nền xanh đậm, chữ kem, nhấn vàng, viền vuông, thanh tim và thoại ngang với chân dung như bản trình duyệt. Bản Java có thêm khung gỗ và ô vật phẩm thật của Ninja Adventure. Đã đồng bộ màn chính, HUD, thoại, túi đồ, chọn nhân vật/độ khó, cửa hàng, sổ, bản đồ, cài đặt, tạm dừng, phán quyết, thất bại và panel dev. Các bảng bàn phím giữ cách điều khiển Swing quen thuộc. Không thêm chỉ số năng lượng hoặc hệ độ hiếm giả cho vũ khí không có dữ liệu tương ứng.

Asset dùng trực tiếp trong UI gồm Theme Wood nine_path_panel_2, button_normal/hover/pressed, inventory_cell, arrow_right, cùng heart, stamp, bell, coin, rice, sprite vũ khí và portrait trong manifest cũ. Khung dùng 9-slice và ảnh nearest-neighbor. Font kiểm tra dấu Việt và dùng font hệ thống nếu thiếu glyph. Ảnh trong verification/ gồm ảnh HTML có sẵn và ảnh mới do Java2D dựng.

## Boss

Mỗi boss có dải khoảng cách, tốc độ, mức đi vòng và vùng hoạt động riêng. Điểm xếp kỹ năng dùng khoảng cách, vị trí, vận tốc quan sát kể từ lần lấy mẫu trước, pha, thời gian hồi và đòn gần nhất. Boss giữ thời gian báo và cửa sổ hồi phục, không tăng sinh lực để bù máy chọn đòn.

| Boss | Lối giao tranh |
|---|---|
| Ông Tre | Áp sát chậm và chọn dậm khi gần, gai khi người chơi giữ tầm xa. |
| Ếch Già | Nảy vào khoảng giữa hoặc đổi góc để phun. |
| Mực Rêu | Giữ cự ly và lùi sang bên, ưu tiên luồng nước hoặc vũng nước. |
| Giáp Đỏ | Đi nghiêng ngắn rồi áp sát, chọn chém lao hoặc thế thủ ở gần. |
| Thần Gió | Đi vòng nhanh, đổi góc giữa quạt lông và vùng đóng băng. |
| Chồn Chúa | Đổi hướng và áp sát, xen hòm mồi với vồ. |
| Độc Nhãn | Duy trì tầm tia, đổi sang dậm khi bị áp sát. |
| Khối Nhầy | Cự ly trung bình, ưu tiên nhảy. Chiêu triệu hồi vào máy chọn từ pha 2. |
| Lửa Lớn | Giữ cự ly để luân phiên hàng đạn và khu vực than nóng. |
| Bóng Trắng | Hay đổi phía, gây áp lực vùng hoặc đạn bóng ma. |
| Rồng Lam | Đi vòng rộng, chọn thế vây bằng băng hoặc đổi hướng kiểm soát sân. |

## Xác minh

OpenJDK 21 qua suite Java và mã adapter JUnit kèm theo. Đã lặp quy trình bà Mây ở Bến Mù, callback một lần, thoại rỗng, hủy thoại, dịch chuyển, focus reset, khóa lồng nhau, và hồi quy điều hướng 1.6. Dùng mô phỏng 11 boss tại đấu trường gốc, kiểm tra di chuyển hợp lệ, lựa chọn đòn, cố định hướng khi báo, ngắt đòn, chuyển pha và chết giữa báo đòn. Xem số liệu quan sát trong verification/boss-activity.tsv. Đã render cảnh bằng Java2D và kiểm tra ba kích thước. Đây là bản Swing/Java2D để tiếp tục chạy từ JDK 21. Chưa chuyển UI sang JavaFX, chưa kiểm thử phiên cửa sổ Windows, thiết bị âm thanh thật hoặc xác nhận cảm giác cân bằng bằng một lượt chơi tay từ đầu đến cuối.
