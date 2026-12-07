# Kiến trúc bản Java

Java 21, Swing và Java2D phục vụ dự án với sprite nhỏ và gameplay cục bộ. Swing, Java2D và Java Sound nằm trong Java desktop. JAR chạy bằng thư viện chuẩn, không cần tải JavaFX hoặc framework đồ họa. Maven phụ trách build và JUnit.

1. GameWindow điều phối các bước 1/120 giây. InputState giữ phím đang nhấn, cờ sự kiện nhấn một lần và bộ đệm phím chạm nhanh. Mất focus xóa trạng thái phím.
2. GameSession.update điều phối QuestController, Combat, va chạm WorldMap và Enemy. Player sở hữu trạng thái vận động và đòn đã cam kết.
3. WorldRenderer đọc mô phỏng, cache địa hình, xếp cảnh vật theo Y và vẽ nearest-neighbor. GameCanvas phóng khung theo bội nguyên.
4. SaveStore ghi tệp tạm rồi chuyển thành tệp chính. DeveloperLab tạo phiên thử với bản sao Inventory và Progress cùng registry dùng chung. F2 trả đối tượng phiên gốc về GameWindow.

## Hướng vũ khí

Renderer bản HTML dùng góc vận tốc trực tiếp cho đa số đạn và xoay nhiều sprite cầm quanh tâm ảnh. Trong asset 16×16, đầu Kunai nằm trên phải, chuôi nằm dưới trái. Y dương hướng xuống nên trục gốc là −45°. Projectile.Art.KUNAI dùng atan2(vy, vx) − (−π/4). Renderer đọc vận tốc hiện tại mỗi lần vẽ, còn Shuriken dùng nhịp tự quay.

Bảng poses.tsv ghi riêng tọa độ tay cầm, góc gốc, kiểu vận động và tỷ lệ nguyên cho từng vũ khí. WeaponPose đổi độ sang radian. Hướng di chuyển không ghi đè hướng tấn công đã chốt trong Player.Attack. Renderer phân lớp vũ khí trước/sau thân. Combat và debug đọc cùng điểm phóng. Hitbox dùng hình học bám theo góc quét trong cửa sổ hoạt động hoặc nón hẹp khi đâm, có dung sai theo bán kính kẻ địch.

tools/extract.cjs tái tạo TSV từ source HTML 1.4 khi cần phát triển dữ liệu. JAR đọc TSV bằng Java. Audio Java Sound dùng bản AU µ-law chuyển trực tiếp từ MP3 của pack.
