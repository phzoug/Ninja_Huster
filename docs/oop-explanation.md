# Bảo vệ bài tập lớn OOP Java

| Kiến thức | Vị trí | Tác dụng |
|---|---|---|
| Đóng gói | Actor.takeDamage/heal, Inventory.spend | Bảo vệ giới hạn máu và chỉ số túi đồ. |
| Kế thừa | Player và Enemy kế thừa Actor. Boss kế thừa Enemy. | Tái sử dụng vị trí, hướng và máu. Factory cấp chiến thuật riêng. |
| Đa hình | Weapon.attack(Context) của MeleeWeapon, ProjectileWeapon, UtilityWeapon | Cùng lời gọi thực hiện chém, phóng, ném bom hoặc đặt hộ thuẫn. |
| Trừu tượng | Damageable, Weapon.Context, Enemy.Strategy | Mô tả hợp đồng của các thành phần để hệ thống gọi đúng mục đích. |
| Composition | GameSession chứa Combat, QuestController, Progress và Inventory | Phân trách nhiệm và sở hữu dữ liệu theo phiên. |
| Generic và Collection | Registry<T>, Set trong Progress, List trong Combat | Dùng ID ổn định, kiểm tra trùng lặp và lưu nhiều thực thể. |
| File và exception | Tables.open, SaveStore.read/write | Báo thiếu tài nguyên, đọc phiên bản và từ chối tệp lưu sai. |

Đoạn trích trong Actor.takeDamage thể hiện invariant giữ máu trong giới hạn.

```java
if (!Double.isFinite(amount) || amount < 0) throw new IllegalArgumentException("Sát thương không hợp lệ");
double actual = Math.min(health, amount);
health -= actual;
return actual;
```

Combat gọi đa hình tại đúng tick phát đòn.

```java
if(attack.releaseAt(p.age())) {
    game.sound(attack.weapon.definition().sound());
    attack.weapon.attack(context(p,attack,attack.weapon.definition().hit()));
}
```

## Design pattern

- **State machine theo enum.** Enemy.State đi từ WATCH đến CHASE, TELL, ATTACK và RECOVER. Enemy.transition đặt lại tuổi pha. Player.begin quản lý các trạng thái nhân vật. Đây là cách triển khai máy trạng thái gọn, chưa tách mỗi trạng thái thành một lớp.
- **Strategy.** Enemy.Strategy.pick chọn mẫu đòn. Enemy.Pattern chứa Enemy.Action để thực thi khi hết báo đòn. Có thể thêm chiến thuật mà không sửa vòng lặp trung tâm.
- **Factory.** Enemy.Factory.spawn tạo thực thể dùng chung giữa bản đồ và công cụ dev. Weapon.create tạo các nhóm vũ khí từ Definition và WeaponPose.
- **Association và Aggregation.** Projectile giữ tham chiếu tới vũ khí nếu có. GameSession và DeveloperLab chia sẻ Content chỉ đọc. Combat tạo Context để vũ khí gọi qua giao diện.
- **Dependency inversion.** Vũ khí phụ thuộc Context. GameSession nhận Consumer âm thanh từ bên ngoài, nên mô phỏng kiểm thử chạy với thiết bị âm thanh giả lập bằng hàm rỗng.

Khi demo, mở sân tập, đổi kiếm → Kunai → cung, bật điểm neo và bấm từng tick. Sau đó spawn Rồng Lam, ép kỹ năng và thoát F2 để minh họa phiên chơi riêng.
