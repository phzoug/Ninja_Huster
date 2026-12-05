# Developer Mode bản Java

Chạy với **--dev**, nhấn F2. Mở từ màn hình chính sẽ vào Sân Tập Tam Tộc. Mở giữa lượt sẽ tạo phiên thử từ bản sao. F2 khôi phục đối tượng game gốc. Bấm **Gọn** để lấy chỗ cho cảnh, hoặc bấm sân chơi để trả focus WASD.

| Tab | Tác vụ |
|---|---|
| Bản đồ | Dịch chuyển, chọn tọa độ pixel bằng chuột, quay lại, no-clip, mở chốt và đặt lại khu vực. |
| Quái | Spawn đối tượng thật, cấu hình HP, đóng băng mục tiêu, tạo ba đợt, ép giai đoạn hoặc đánh thử kỹ năng. |
| Vũ khí | Trang bị hoặc thả vũ khí, thả/cho vật phẩm, xem sprite, nhập góc và chạy hoạt ảnh. |
| Nhân vật | Đổi vai, thử kỹ năng, hồi sức, hồi sinh, bất tử và chỉnh chỉ số. |
| Debug | Va chạm, AI, tay cầm, điểm phóng, hướng, input và thống kê chiến đấu. |
| Truyện | Sửa mốc, xem thoại và thử phán quyết. |
| Asset | Tìm sprite đã đóng gói, nghe âm thanh và tra danh mục pack. |
| Hệ thống | Thời gian, từng tick, slot thử và báo cáo văn bản. |
| Lệnh | Gợi ý cú pháp qua help, lịch sử và thông báo lỗi. |

```text
yard | teleport <map> [x y] | back | reset map
spawn enemy|boss|weapon|item <id> [n]
give <id> [n] | equip <weapon> | character <id>
god on|off | noclip on|off | heal | revive | clear
unlock weapons|maps|characters
set speed|damage|defense|crit|maxhp|difficulty <value>
boss phase <1–3> | boss skill <id>
quest complete|reset <id> | dialog <id> | verdict public|sealed
debug ai|hitbox|anchor|terrain on|off
pause on|off | ai on|off | step | timescale <0.1–4>
aim <degrees> | preview | slot save|load | save report
reset stats|player | help
```

Ví dụ chạy từng lệnh: yard, equip kunai, aim 315, debug anchor on, timescale 0.2, preview. Xem tiếp bằng pause on và step. Mỗi bước thường bằng 1/120 giây mô phỏng. Giới hạn 12 đối tượng mỗi lệnh, 60 quái thử còn sống, 64 vật phẩm dưới đất. Slot thử lưu tiến trình, nhân vật, túi đồ, vị trí, độ khó.

Tab **Chỉ đường** từ 1.6 cung cấp mục đang theo dõi, dự báo cổng qua bản đồ, toạ độ waypoint, trạng thái từng cổng và lớp vẽ đường. Bạn có thể tái tạo một mốc trong danh sách 23 bước bằng **Đến giai đoạn**, sau đó bấm **Tính lại tuyến** hoặc **Dịch tới mục tiêu** để đối chiếu vị trí. Thực hiện trong phiên thử riêng.
