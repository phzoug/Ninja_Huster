# Ninja_Huster

**ĐẠI HỌC BÁCH KHOA HÀ NỘI**  
**BÁO CÁO BÀI TẬP LỚN – MÔN LẬP TRÌNH HƯỚNG ĐỐI TƯỢNG (OOP)**

---

### 1. Thông tin nhóm
* **Tên đề tài:** Xây dựng game hành động 2D Ninja_Huster bằng Java
* **Nhóm:** `[Điền tên/số nhóm]`
* **Mã lớp học:** `[Điền mã lớp học]`
* **Giảng viên hướng dẫn:** `[Điền tên giảng viên]`

### 2. Danh sách thành viên

| STT | Họ và tên | MSSV | Vai trò |
| :---: | :--- | :---: | :---: |
| 1 | Vũ Thanh Phong | 202516219 | Nhóm trưởng |
| 2 | Đoàn Ngọc Quang | 2015216233 | Thành viên |
| 3 | Phạm Anh Quân | 202516226 | Thành viên |
| 4 | Nguyễn Nam Thành | `[Điền MSSV]` | Thành viên |
| 5 | Nguyễn Quang Minh | `[Điền MSSV]` | Thành viên |

---



Game hành động 2D tiếng Việt chuyển từ bản HTML 1.4 sang **Java 21, Swing và Java2D**. Java chạy mô phỏng, điều khiển, chiến đấu, AI, giao diện, lưu và công cụ dev. Maven quản lý build và JUnit 5. Bản chạy dùng thư viện chuẩn của Java.

## Chạy trên Windows

Cài **JDK 21** có hỗ trợ desktop. Mở PowerShell tại thư mục có JAR.

```powershell
java -version
java -jar NinjaBenMu_Java21_v1.7.jar
java -jar NinjaBenMu_Java21_v1.7.jar --dev
```

Lệnh cuối cho phép nhấn **F2** để mở hoặc đóng Developer Mode. Bản JAR dựng sẵn chơi ngoại tuyến.

| Nơi mở source | Cách làm |
|---|---|
| IntelliJ IDEA | Giải nén, chọn **File → Open** thư mục có pom.xml. Chọn **Project SDK 21**. Mở src/main/java/vn/benmu/Main.java và chạy hàm main. |
| Eclipse | **File → Import → Maven → Existing Maven Projects**. Chọn thư mục có pom.xml và JDK 21 trong **Installed JREs**. Mở Main.java → **Run As → Java Application**. |
| Dòng lệnh | `mvn test`, `mvn clean package`, rồi `java -jar target/ninja-ben-mu-1.7.0.jar`. |

Trong **Run Configuration**, đặt `--dev` vào **Program arguments** nếu cần. Lần đầu Maven cần tải plugin và JUnit. Trên Linux, `sh tools/check.sh` chạy các kiểm thử Java trực tiếp. `java -jar … --check` chỉ xác minh registry dữ liệu.

## Điều khiển

| Phím | Tác dụng |
|---|---|
| WASD / mũi tên | Di chuyển |
| J / chuột trái | Tấn công. Di chuột trên cảnh để ngắm. |
| Space / C giữ / V | Lăn / ẩn bước / ném sỏi |
| E / F / X / Q | Tương tác / sáo / kỹ năng / cơm nắm |
| I / R / Esc / M | Túi đồ / sổ thám du / tạm dừng / âm thanh |
| 1 / 2 / 3 | Trang bị kiếm, búa hoặc cung khi đã mở |

Tìm hai chứng cứ về lệnh giả của Hội Mặt Trắng, đối đầu Rồng Lam, rồi tới Nhà Sổ Mật nhận Cúp Sáu Dấu. Bản Java lưu tại `.ninja-ben-mu/java-save.properties` trong thư mục người dùng. Lab dùng `java-lab.properties`. Đèn trạm và chuyển cổng đặt điểm hồi sinh. Tệp JSON của bản HTML dùng định dạng riêng.

## Mở rộng mã nguồn

- `vn.benmu` điều phối vòng chơi, chiến đấu, AI, nhiệm vụ, renderer, save và công cụ dev. `vn.benmu.model` chứa thực thể, túi đồ và tiến trình. `vn.benmu.combat` chứa vũ khí, chuyển động và đạn. `vn.benmu.world` đọc dữ liệu, registry và va chạm.
- Thêm vũ khí tương thích bằng một dòng trong `weapons.tsv` và một dòng neo trong `poses.tsv`. Vũ khí mới xuất hiện tự động trong menu dev.
- Thêm quái bằng `enemies.tsv`, clip bằng `clips.tsv`, sprite trong `assets.tsv` và spawn trong `map-*.tsv`. Dùng profile AI đã có hoặc bổ sung chiến thuật trong `BossPatterns`.
- Thêm nhân vật bằng `heroes.tsv`, sprite gốc tương thích trong manifest và kỹ năng tương ứng trong `Combat.usePower`.

Nếu gặp UnsupportedClassVersionError, kiểm tra cấu hình chạy và `java -version` đều dùng Java 21. Nếu mất âm thanh, bấm M để kiểm tra tắt tiếng và chọn lại bộ phát mặc định của hệ điều hành.

Đọc [kiến trúc](docs/architecture.md), [OOP và mẫu thiết kế](docs/oop-explanation.md), [lệnh developer](docs/developer.md) và [báo cáo kiểm thử](docs/validation.md). Đi kèm các sơ đồ ở `docs/uml`.

Đồ họa và âm thanh từ **Ninja Adventure – Asset Pack** của Pixel-Boy và AAA. [CC0](docs/NINJA_ADVENTURE_CC0.txt) và [trang gốc](https://pixel-boy.itch.io/ninja-adventure-asset-pack).

## Nhiệm vụ và chỉ đường 1.6

| Phím | Tác dụng |
|---|---|
| R | Mở sổ, vào tab **Nhiệm vụ** để chọn mục cần theo dõi. |
| N | Xem bản đồ thế giới, vùng đã ghé và tuyến qua các cổng. |
| G | Bật/tắt nhanh chỉ đường. |
| Esc | Chọn **Cài đặt chỉ đường** để đổi Đầy đủ, Tối giản hoặc Tắt. |

HUD hiển thị mục tiêu cụ thể và khu vực cần tới. Khoảng cách đo bằng ô địa hình của **chặng hiện tại** tới mục tiêu hoặc cổng kế tiếp. Mũi tên chỉ một waypoint đi được. Vào gần, dấu chuyển sang đối tượng cần tương tác. Tuyến màu vàng là nhiệm vụ chính, xanh ngọc là việc phụ. Kho bí mật chỉ được đánh dấu sau khi người chơi phát hiện.

Bản 1.6 đọc tiếp tệp Java 1.5. Lựa chọn nhiệm vụ theo dõi được ghi thêm vào cùng tệp. Xem [thuật toán, kiểm thử và giới hạn](docs/navigation.md).

## Bản 1.7

Bản Java desktop có khung giao diện Theme Wood, HUD nhân vật và boss, túi đồ dạng ô, thoại chân dung và cửa hàng có xem trước. Tiến trình Java 1.6 được giữ. Developer Mode mở bằng F2 còn có thông tin focus, nơi giữ khóa input, thời gian AI/render, chiến thuật hiện tại của boss và xuất nhật ký. Khi lỗi render hoặc update, game dừng mô phỏng và ghi `java-error.log` trong thư mục tiến trình. Xem [báo cáo](docs/polish-1.7.md).
