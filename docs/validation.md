# Kiểm thử và đối chiếu 1.4 → Java 1.5

| Nhóm | Bản Java | Mức tương đương |
|---|---|---|
| Bản đồ và tài nguyên | 15 khu vực chơi, thêm Sân Tập Tam Tộc riêng cho lab. Tileset, lớp cảnh vật, điểm NPC, quái, cổng, kho và âm nhạc trích từ dữ liệu 1.4. | Bố cục, điểm và va chạm giữ theo dữ liệu. Giao diện Swing bố trí lại. |
| Cốt truyện | Mở đầu, đèn Đông–Tây–Giữa, hai chứng cứ, hai lựa chọn, Cúp Sáu Dấu, nhiệm vụ NPC, cửa hàng và kho bí mật. | Tuyến chính và phần lớn tương tác đã chuyển. |
| Chiến đấu | 27 vũ khí, 6 nhân vật, 3 mức khó, 33 quái thường và 11 boss. Có phóng đạn, hồi chiêu, lăn, sáo, núp, sỏi, cháy, chậm và cửa sổ hồi. | AI và nhịp boss được triển khai lại bằng Strategy. Nhịp và một số hiệu ứng đặc thù khác bản HTML. |
| Hướng vũ khí | Điểm neo riêng, lớp trước/sau, vung, đâm, giương, ném và thi triển. Tâm phóng đọc từ pose. Kunai bù +45° theo vận tốc. Shuriken tự quay. | Quy tắc mới. Hitbox dùng hình học theo bán kính, với dung sai. |
| Tiến trình | Java Properties ghi nguyên tử, tách slot thường và lab, lưu checkpoint. | Tệp JSON bản HTML chưa nhập trực tiếp vào Java. Bản Java dùng tệp riêng. |
| Dev | Bản đồ, tọa độ, quái, boss, vật phẩm, nhân vật, hitbox, AI, phím, âm thanh, chiến đấu, console và slot thử. | Panel Swing đã viết lại. Một số nhóm thao tác 1.4 như sửa hàng loạt thông số vũ khí hoặc xem trước tệp chưa nhúng còn ở mức danh mục. |
| Thiết bị | Desktop với bàn phím/chuột. | Giao diện nút cảm ứng của HTML chưa được đưa sang Java. |

## Kết quả chạy kiểm thử

- OpenJDK 21.0.13.1 chạy suite Java trực tiếp. Có adapter JUnit 5 với cùng các kiểm thử. Môi trường hiện tại thiếu Maven, nên chưa chạy lệnh mvn test.
- 361 góc Kunai, cập nhật theo vận tốc khi đổi hướng, điểm phóng phía trước tay và quy tắc tự quay của Shuriken.
- WASD chéo giữ tốc độ, phím nhấn trong một bước được đệm, nhả phím và mất focus dừng chuyển động. Đi phải khi đang ngắm trái. Đạn xuất hiện sau mốc phát đòn, có va chạm và sinh lực nằm trong biên.
- Kiểm tra tìm đường tại mọi bản đồ. Thắng Ông Tre bằng input thông thường trong phiên Java, với luật sát thương và phần thưởng thật.
- Chạy chuỗi tương tác từ trao thư đến nhận Cúp Sáu Dấu. Fixture đánh bại các boss để kiểm tra độc lập các cổng, điều kiện, mốc nhiệm vụ và save. So sánh byte của save chính sau thao tác trong phiên thử. Bài này xác nhận tiến trình, chưa phải một lượt đánh tay toàn bộ chiến dịch.
- Java2D sinh khung thật cho 16 map, 44 loại kẻ địch, các kỹ năng theo registry boss, và tổ hợp 27 vũ khí × 6 nhân vật × 6 hướng. Kiểm tra biên khung nguồn. Kiểm tra giải mã PCM của 41 bản nhạc.
- Đã quan sát khung bến và nhóm vũ khí đại diện từ renderer Java. Các khung có tại verification/. Máy kiểm thử chỉ có Java desktop headless, nên cửa sổ Swing trên Windows, chuột vật lý và thiết bị phát âm thanh chưa được xác minh trực tiếp.

## Lỗi đã xử lý trong bản Java

Đầu Kunai bị lệch vì thiếu hiệu chỉnh sprite. Vũ khí cầm xoay quanh tâm ảnh gây lệch chuôi. Hướng di chuyển và ngắm được tách riêng. Đạn rời từ tay; đòn chém dùng cửa sổ và góc quét; đòn đâm dùng hình nón riêng. Đầu vào có đệm nhấn/thả và xóa trạng thái khi mất focus.
