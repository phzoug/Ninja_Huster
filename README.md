# Ninja_Huster

**ĐẠI HỌC BÁCH KHOA HÀ NỘI**  
**BÁO CÁO BÀI TẬP LỚN – MÔN LẬP TRÌNH HƯỚNG ĐỐI TƯỢNG (OOP)**

## 1. Thông tin nhóm

| Mục | Thông tin |
| --- | --- |
| Tên đề tài | Ninja_Huster |
| Nhóm | 06 |
| Mã lớp học | 172865 |
| Giảng viên hướng dẫn | Trần Nhật Hóa |

## 2. Danh sách thành viên

| STT | Họ và tên | MSSV | Vai trò |
| :---: | --- | :---: | --- |
| 1 | Vũ Thanh Phong | 202516219 | Nhóm trưởng |
| 2 | Đoàn Ngọc Quang | 202516233 | Thành viên |
| 3 | Phạm Anh Quân | 202516226 | Thành viên |
| 4 | Nguyễn Nam Thành | 202516260 | Thành viên |
| 5 | Nguyễn Đoàn Quang Minh | 202516177 | Thành viên |

## 3. Giới thiệu

**Ninja_Huster** là game hành động và phiêu lưu 2D bằng tiếng Việt. Người chơi khám phá bản đồ, trò chuyện với NPC, tìm chứng cứ và chiến đấu với quái vật. Nhiệm vụ chính là tìm hai chứng cứ về lệnh giả của Hội Mặt Trắng, đối đầu Rồng Lam rồi đến Nhà Sổ Mật nhận Cúp Sáu Dấu.

Game sử dụng **Java 21** cho mô phỏng, điều khiển, chiến đấu, AI và lưu tiến trình. **Swing** quản lý cửa sổ và các bảng tương tác, **Java2D** dựng bản đồ, nhân vật và hiệu ứng. Giao diện pixel art gồm túi đồ dạng ô, hội thoại có chân dung, cửa hàng có xem trước trang bị và thanh sinh lực của boss.

## 4. Cài đặt và chạy game

### Chạy trên Windows

Cài **JDK 21**, giải nén gói chạy rồi mở `Choi_Game.bat`. Để dùng công cụ kiểm thử, mở `Developer_Mode.bat` rồi nhấn **F2** trong game. Gói chạy hỗ trợ chơi ngoại tuyến.

Nếu chạy bằng PowerShell, mở terminal tại thư mục chứa tệp JAR, kiểm tra Java rồi chạy game:

```powershell
java -version
java -jar NinjaBenMu_Java21_v1.7.jar
```

Để chạy với Developer Mode:

```powershell
java -jar NinjaBenMu_Java21_v1.7.jar --dev
```

### Chạy từ mã nguồn

| Công cụ | Cách chạy |
| --- | --- |
| IntelliJ IDEA | Chọn **File → Open**, mở thư mục chứa `pom.xml` và đặt **Project SDK** là JDK 21. Chạy hàm `main` trong `src/main/java/vn/benmu/Main.java`. |
| Eclipse | Chọn **File → Import → Maven → Existing Maven Projects**, mở thư mục chứa `pom.xml` và chọn JDK 21 trong **Installed JREs**. Mở `Main.java`, chọn **Run As → Java Application**. |
| Maven | Mở terminal tại thư mục chứa `pom.xml` và chạy các lệnh bên dưới. |

```powershell
mvn test
mvn clean package
java -jar target/ninja-ben-mu-1.7.0.jar
```

Lần đầu chạy Maven cần kết nối mạng để tải plugin và JUnit 5. Khi chạy từ IDE, thêm `--dev` vào **Program arguments** nếu muốn dùng phím **F2**.

## 5. Điều khiển

| Phím | Tác dụng |
| --- | --- |
| WASD hoặc phím mũi tên | Di chuyển |
| J hoặc chuột trái | Tấn công. Di chuột trên màn chơi để ngắm. |
| Space | Lăn né |
| Giữ C | Ẩn bước |
| V | Ném sỏi |
| E | Tương tác |
| F | Thổi sáo |
| X | Dùng kỹ năng |
| Q | Dùng cơm nắm |
| I | Mở túi đồ |
| R | Mở sổ thám du |
| N | Mở bản đồ thế giới |
| G | Bật hoặc tắt chỉ đường |
| Esc | Mở menu tạm dừng |
| M | Bật hoặc tắt âm thanh |
| 1 / 2 / 3 | Trang bị kiếm, búa hoặc cung khi đã mở khóa |

## 6. Nhiệm vụ và chỉ đường

- Nhấn **R** và mở tab **Nhiệm vụ** để chọn mục cần theo dõi.
- HUD hiển thị mục tiêu, khu vực cần đến và khoảng cách tính theo số ô địa hình của chặng hiện tại. Khi nhiệm vụ nằm ở bản đồ khác, chỉ dẫn dẫn tới cổng kế tiếp trên tuyến.
- Mũi tên chỉ tới một điểm có thể tiếp cận. Khi đến gần, biểu tượng đánh dấu trực tiếp đối tượng cần tương tác. Tuyến vàng là nhiệm vụ chính, tuyến xanh ngọc là nhiệm vụ phụ.
- Nhấn **N** để xem các khu vực đã ghé và tuyến qua các cổng. Kho bí mật được đánh dấu sau khi người chơi khám phá.
- Mở **Esc → Cài đặt chỉ đường** để chọn **Đầy đủ**, **Tối giản** hoặc **Tắt**. Lựa chọn nhiệm vụ đang theo dõi được lưu cùng tiến trình.

## 7. Lưu tiến trình và công cụ kiểm thử

Game lưu tiến trình tại `.ninja-ben-mu/java-save.properties` trong thư mục người dùng. Developer Mode dùng tệp riêng `java-lab.properties`. Đèn trạm và việc chuyển qua cổng thiết lập điểm hồi sinh.

Developer Mode hiển thị thông tin về vùng đang nhận điều khiển, trạng thái khóa điều khiển, thời gian xử lý AI và dựng hình, cùng chiến thuật hiện tại của boss. Khi vòng cập nhật hoặc dựng hình gặp lỗi, game dừng mô phỏng và ghi `java-error.log` trong thư mục tiến trình.

| Lệnh | Công dụng |
| --- | --- |
| `mvn test` | Chạy kiểm thử JUnit 5. |
| `sh tools/check.sh` | Chạy bộ kiểm thử Java trực tiếp trên Linux. |
| `java -jar NinjaBenMu_Java21_v1.7.jar --check` | Kiểm tra danh mục dữ liệu game đã đăng ký. |

Nếu gặp `UnsupportedClassVersionError`, kiểm tra `java -version` và cấu hình chạy trong IDE để chắc chắn cả hai dùng Java 21. Nếu mất âm thanh, kiểm tra trạng thái tắt tiếng bằng **M** và thiết bị phát mặc định của hệ điều hành.

## 8. Cấu trúc và mở rộng mã nguồn

| Package | Trách nhiệm |
| --- | --- |
| `vn.benmu` | Điều phối vòng chơi, chiến đấu, AI, nhiệm vụ, dựng hình, lưu tiến trình và công cụ kiểm thử. |
| `vn.benmu.model` | Quản lý thực thể, túi đồ và tiến trình. |
| `vn.benmu.combat` | Xử lý vũ khí, chuyển động và đạn. |
| `vn.benmu.world` | Đọc dữ liệu thế giới, quản lý danh mục dữ liệu và xử lý va chạm. |

- **Vũ khí** — Khai báo thông số trong `weapons.tsv` và điểm neo trong `poses.tsv`. Vũ khí tương thích xuất hiện trong menu Developer Mode.
- **Quái vật** — Khai báo thông số trong `enemies.tsv`, hoạt ảnh trong `clips.tsv`, sprite trong `assets.tsv` và vị trí xuất hiện trong `map-*.tsv`. Chiến thuật boss được quản lý trong `BossPatterns`.
- **Nhân vật** — Khai báo trong `heroes.tsv`, đăng ký sprite trong danh mục tài nguyên và bổ sung kỹ năng tương ứng trong `Combat.usePower`.

## 9. Tài liệu

- [Kiến trúc hệ thống](docs/architecture.md)
- [Lập trình hướng đối tượng và mẫu thiết kế](docs/oop-explanation.md)
- [Thuật toán và kiểm thử chỉ đường](docs/navigation.md)
- [Hướng dẫn Developer Mode](docs/developer.md)
- [Báo cáo kiểm thử](docs/validation.md)
- [Báo cáo giao diện và điều khiển](docs/polish-1.7.md)
- [Sơ đồ UML](docs/uml)

## 10. Tài nguyên

Đồ họa và âm thanh sử dụng **Ninja Adventure – Asset Pack** của **Pixel-Boy và AAA**. Xem [trang gốc của bộ tài nguyên](https://pixel-boy.itch.io/ninja-adventure-asset-pack) và [giấy phép CC0](docs/NINJA_ADVENTURE_CC0.txt).
