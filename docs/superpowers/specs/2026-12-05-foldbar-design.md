# Foldbar: launcher tìm kiếm kiểu Raycast cho Galaxy Z Fold8

Ngày: 2026-12-05. Tên "Foldbar" là tên tạm.

## 1. Ý định

Một ô tìm kiếm bật lên ngay trên màn hình chính khi vuốt xuống, gõ vài chữ là tới thẳng app, trang
cài đặt, danh bạ, tin nhắn hoặc file, không phải lần qua các trang icon. Dùng cho đúng một máy:
Galaxy Z Fold8 (SM-F971B) của chủ máy, đã root, cài tay.

Vì sao: chủ máy muốn trải nghiệm Raycast trên macOS (gõ là tới) ngay trên điện thoại, kèm vài thao
tác quản lý app mà giao diện gốc bắt đi nhiều bước.

## 2. Mục tiêu, ngoài phạm vi, điều phải tránh

**Mục tiêu (chủ máy nêu)**

1. Vuốt xuống ở giữa màn hình chính thì ô tìm kiếm hiện ra.
2. Tìm được: app, trang cài đặt, danh bạ, tin nhắn, file.
3. Enter hoặc chạm vào kết quả thì nhảy thẳng tới đó.
4. Nhấn giữ một app thì có: disable, xoá app, xoá data.
5. Lệnh `/remind {nội dung} {ngày} {giờ}` hiểu ngày giờ viết tự nhiên ("ngày mai" phải hiểu là
   ngày mai, không báo lỗi).

**Ngoài phạm vi (bản này không làm)**

- Phát hành lên Play Store, chạy trên máy khác.
- Thay launcher mặc định; widget; sắp xếp icon.
- Tin nhắn Zalo, Messenger, v.v. Chỉ SMS/MMS trong kho tin nhắn hệ thống.
- Tìm theo nội dung bên trong file; tìm web; máy tính; lệnh khác ngoài `/remind`.
- Đồng bộ, sao lưu, tài khoản.
- Đẩy lời nhắc sang Samsung Reminder hay Calendar.

**Điều phải tránh (làm được mà dính những cái này thì coi như hỏng)**

- Làm hỏng màn hình chính. Hook lỗi thì One UI Home phải chạy y như chưa có hook.
- Xoá app hoặc xoá data mà không hỏi lại.
- Mở chậm tới mức thấy trễ so với cú vuốt.
- Gửi bất cứ dữ liệu nào ra ngoài máy. App không xin quyền INTERNET.

## 3. Ràng buộc (đã kiểm chứng trên máy ngày 2026-12-05)

- Máy: SM-F971B, Android 17 (SDK 37), One UI 9, One UI Home 18.0.03.29
  (`com.sec.android.app.launcher`), arm64.
- Root: bootloader khoá, KernelSU v3.3.1 ở Jailbreak mode (nạp sau khi boot). Zygisk (NeoZygisk bản
  Samsung PostBoot) và Vector 2.2 (API 102) chỉ hoạt động sau khi chủ máy bấm **Soft reboot trong
  KernelSU** sau mỗi lần khởi động máy. Trước bước đó: không có hook, và có thể chưa có `su`.
- Mức log hệ thống đặt ở Warning (`log.tag=W`): `Log.i`/`Log.d` bị bỏ. Log chẩn đoán phải dùng
  `Log.w` trở lên.
- `su` từ adb shell không chạy được trên máy này (chưa rõ nguyên nhân). `su` từ tiến trình app
  **chưa được kiểm chứng**; xem mục 9.
- Máy build: macOS, Android SDK tại `/opt/homebrew/share/android-commandlinetools` (build-tools
  36.1.0, platform android-36 và android-37.0), JDK 17/21 của Homebrew, Gradle của Homebrew, adb.

## 4. Các cách tiếp cận đã cân nhắc

Khác nhau ở cách bắt cú vuốt xuống trên màn hình chính; phần tìm kiếm, nhấn giữ và `/remind` giống
nhau ở mọi cách.

| Cách | Được | Mất |
|---|---|---|
| A. App thay launcher mặc định | Cử chỉ thuộc về mình hoàn toàn | Mất One UI Home, widget, bố cục; phải tự làm màn hình chính |
| B. Lớp phủ trong suốt trên One UI Home | Giữ nguyên màn hình chính | Nuốt cú chạm vào icon, dễ gãy |
| C. Giữ One UI Home, gọi bằng One Hand Operation+ | Không cần root, luôn chạy | Không phải vuốt giữa màn hình |
| D. Hook vào One UI Home qua Vector (Xposed) | Đúng cử chỉ, giữ nguyên màn hình chính | Phụ thuộc Zygisk + Vector; mất sau mỗi lần khởi động cho tới khi Soft reboot; bản cập nhật launcher có thể làm gãy |

**Chủ máy chọn D** ("mình rút thẳng vô luôn" khi biết máy đã root), sau khi đã chấp nhận C lúc
chưa tính tới root. D đã được kiểm chứng bằng bản thử `spike-hook/`: vuốt xuống giữa màn hình chính
mở được một app khác thay cho bảng thông báo.

**Lựa chọn của người viết (chủ máy chưa bác):** vì D không sống qua lần khởi động máy, app luôn mở
được bằng icon của nó, nên gán được vào One Hand Operation+ làm đường dự phòng. Đó là toàn bộ phần
"dự phòng"; không viết thêm cơ chế gọi nào khác.

## 5. Thiết kế

### 5.1 Cấu trúc

Một APK duy nhất, vừa là app vừa là module Xposed (lựa chọn của người viết: một thứ để cài và cập
nhật). Trong đó:

- **Hook** (chạy trong tiến trình One UI Home): vài chục dòng, chỉ làm một việc là mở màn hình tìm
  kiếm.
- **Màn hình tìm kiếm** (Activity trong suốt, Jetpack Compose).
- **Các nguồn tìm kiếm**: mỗi nguồn một lớp sau cùng một giao diện chung, để thêm bớt độc lập.
- **Thao tác root** cho app (disable, xoá, xoá data).
- **Lệnh**: một bảng đăng ký lệnh bắt đầu bằng `/`; bản này chỉ có `/remind`.
- **Lời nhắc**: bộ phân tích ngày giờ, kho lưu, hẹn giờ, thông báo.

Ngôn ngữ Kotlin, Gradle một module. minSdk 34, targetSdk 36 (lựa chọn của người viết).

### 5.2 Hook

- Phạm vi: `com.sec.android.app.launcher`.
- Điểm hook: `com.android.systemui.shared.recents.ISystemUiProxy$Stub$Proxy.onStatusBarTouchEvent(MotionEvent)`.
  One UI Home chuyển chuỗi chạm của cú vuốt xuống trên màn hình chính sang System UI qua hàm này
  (khi bật "Vuốt xuống để mở bảng thông báo" trong cài đặt Màn hình chính). Tên không bị xáo trộn.
- Hành vi: ở sự kiện đầu tiên của mỗi cử chỉ, mở màn hình tìm kiếm; nuốt toàn bộ sự kiện của cử chỉ
  đó để bảng thông báo không bung ra. Vuốt từ mép trên cùng vẫn mở thông báo vì System UI tự xử lý.
- Phạm vi kích hoạt (lựa chọn của người viết): mở tìm kiếm cho **mọi** cử chỉ mà launcher chuyển
  qua hàm này, hook không tự đọc trạng thái bên trong launcher. Lý do: chính launcher đã kiểm tra
  "đang ở màn hình chính, trạng thái bình thường, bảng thông báo đang bật" trước khi chuyển (thấy
  trong code đã dịch ngược của bản 18.0.03.29), và các class giữ trạng thái đó bị xáo tên theo từng
  bản. Kết quả mong đợi khi kiểm tay: vuốt ở chỗ trống, trên icon, trên widget của màn hình chính
  đều mở tìm kiếm; vuốt từ mép trên mở thông báo; vuốt trong ngăn ứng dụng và trong app khác không
  mở tìm kiếm. Nếu kiểm tay thấy mở nhầm ở đâu thì ghi lại và hỏi chủ máy, không tự thêm logic đọc
  trạng thái launcher.
- An toàn: mọi thứ trong hook bọc trong try/catch. Không tìm thấy class hoặc hàm, hoặc mở app lỗi,
  thì ghi một dòng `Log.w` và để launcher chạy như gốc (không nuốt sự kiện).
- Dùng API Xposed kiểu cũ (`IXposedHookLoadPackage`, `assets/xposed_init`), đã chạy được trên
  Vector 2.2 trong bản thử.
- Điều kiện phía chủ máy: bật module trong Vector cho One UI Home; bật "Vuốt xuống để mở bảng thông
  báo".

### 5.3 Màn hình tìm kiếm

```
┌────────────────────────────────────┐
│ 🔍 zal|                            │
├────────────────────────────────────┤
│ App      Zalo                    ↵ │
│ Danh bạ  Zalo - anh Tuấn           │
│ Tin nhắn "…gửi qua zalo nha"       │
│ File     zalo_backup.zip           │
│ Setting  Thông báo ứng dụng        │
└────────────────────────────────────┘
```

- Tấm nổi trên nền mờ, phủ lên màn hình đang có. Bàn phím bật sẵn, con trỏ ở ô tìm.
- Màn hình trong của Fold: tấm nằm giữa, rộng tối đa khoảng 600dp. Màn hình ngoài: rộng hết cỡ.
  Gập mở máy khi đang hiện thì giữ nguyên chữ đã gõ.
- Ô trống: hiện các mục dùng gần đây và hay dùng nhất.
- Đóng: nút Back, chạm ra ngoài tấm, hoặc sau khi mở một kết quả. Không nằm trong danh sách ứng
  dụng gần đây. Mỗi lần mở là ô trống.
- Mỗi dòng kết quả: nhãn nguồn, tên, dòng phụ nếu có (số điện thoại, đoạn tin nhắn, đường dẫn).
- Enter (phím trên bàn phím ảo hoặc bàn phím rời) mở kết quả đầu tiên. Chạm mở kết quả được chạm.
- Giao diện sáng/tối theo hệ thống. Chi tiết hình thức để người build quyết.

### 5.4 Tìm kiếm

- So khớp mờ, **không phân biệt dấu tiếng Việt và hoa thường**: gõ `cai dat` ra "Cài đặt", `zl`
  ra "Zalo". Khớp đầu từ và khớp liền mạch được điểm cao hơn khớp rải rác.
- Xếp hạng: điểm khớp, cộng điểm cho mục hay mở (đếm số lần mở, lưu trong máy), rồi ưu tiên nguồn
  theo thứ tự App > Setting > Danh bạ > File > Tin nhắn khi điểm ngang nhau.
- App và Setting lọc tức thì từ chỉ mục trong bộ nhớ, từ ký tự đầu tiên. Danh bạ, tin nhắn, file
  truy vấn nền từ 2 ký tự, kết quả đổ vào khi có, không làm giật danh sách đang hiện.
- Giới hạn số dòng mỗi nguồn để một nguồn không lấn hết danh sách (con số do người build chọn).

| Nguồn | Lấy từ đâu | Chạm thì |
|---|---|---|
| App | Danh sách app có màn hình mở được, **gồm cả app đang bị disable** (hiện mờ) | Mở app. App đang disable: hỏi bật lại |
| Setting | Danh sách tự soạn các trang cài đặt (các `Settings.ACTION_*` chuẩn của Android và các trang Samsung mở được bằng intent), nhãn tiếng Việt và tiếng Anh | Mở đúng trang đó |
| Danh bạ | Danh bạ hệ thống, khớp tên và số | Mở thẻ liên hệ |
| Tin nhắn | SMS/MMS trong kho tin nhắn hệ thống, khớp nội dung và tên/số người gửi | Mở cuộc hội thoại với người đó trong app nhắn tin mặc định (không nhảy được tới đúng tin) |
| File | Tên file trong bộ nhớ dùng chung | Mở bằng app mặc định cho loại file đó |

Danh sách trang cài đặt không thể đầy đủ (Android không có API tìm cài đặt). Bản đầu nhắm các
trang hay dùng: Wi-Fi, Bluetooth, dữ liệu di động, màn hình, âm thanh, pin, bộ nhớ, ứng dụng, thông
báo, vị trí, bảo mật, tài khoản, ngôn ngữ và bàn phím, ngày giờ, tuỳ chọn nhà phát triển, thông tin
máy, NFC, điểm phát sóng, VPN, trợ năng. Trang nào không mở được trên máy thì bỏ khỏi danh sách.

Quyền cần xin: đọc danh bạ, đọc SMS, truy cập toàn bộ file, xem danh sách mọi app, gửi thông báo,
đặt báo thức chính xác. Nguồn nào chưa được cấp quyền thì hiện một dòng "Cấp quyền để tìm …" thay
cho kết quả, chạm vào thì xin quyền; các nguồn khác vẫn chạy.

### 5.5 Nhấn giữ một app

Menu: **Thông tin ứng dụng**, **Disable** (hoặc **Enable** nếu đang tắt), **Xoá app**, **Xoá data**.

- Thực hiện bằng root: `pm disable-user --user 0`, `pm enable`, `pm uninstall` (app hệ thống:
  `pm uninstall --user 0`, tức gỡ cho người dùng hiện tại), `pm clear`.
- Xoá app và Xoá data: luôn có hộp hỏi lại, ghi rõ tên app và việc này không hoàn tác được.
- Disable: làm ngay, kèm nút Hoàn tác vài giây.
- Danh sách cấm đụng (lựa chọn của người viết): chính Foldbar, One UI Home, System UI, Cài đặt,
  KernelSU, gói `android`, bàn phím đang dùng. Với các app này, ba thao tác trên bị ẩn.
- Không có root (chưa Soft reboot, hoặc bị từ chối trong KernelSU): Xoá app chuyển sang hộp thoại
  gỡ cài đặt của hệ thống; Disable và Xoá data hiện mờ kèm lý do; Thông tin ứng dụng luôn dùng được.
- Sau mỗi thao tác, danh sách app cập nhật ngay.

Nhấn giữ các loại kết quả khác: bản này không có menu.

### 5.6 `/remind`

Gõ `/` hiện danh sách lệnh. Gõ `/remind` không kèm gì hiện các lời nhắc sắp tới; nhấn giữ một lời
nhắc để xoá.

`/remind họp team ngày mai 9h` hiện xem trước ngay lúc gõ: "Họp team · Chủ nhật 06/12 09:00".
Enter để đặt, màn hình đóng lại.

Bộ phân tích tìm phần ngày và phần giờ **ở bất kỳ đâu** trong câu; phần còn lại là nội dung.

- Ngày: hôm nay, nay, mai, ngày mai, mốt, ngày mốt, ngày kia, thứ 2…thứ 7, chủ nhật, CN (lần tới
  gần nhất), tuần sau, `15/12`, `15/12/2026`; today, tomorrow, mon…sun, next week.
- Giờ: `9h`, `9h30`, `9:30`, `21h`, `9h sáng/trưa/chiều/tối`, `9am`, `9pm`; tương đối:
  `30 phút nữa`, `2 tiếng nữa`, `in 30 min`, `in 2 hours`.
- Mặc định (lựa chọn của người viết):
  - Có ngày, thiếu giờ: 09:00.
  - Có giờ, thiếu ngày: hôm nay nếu giờ đó chưa qua, không thì ngày mai.
  - Giờ không ghi buổi hiểu theo 24 giờ: `9h` là 09:00. Muốn buổi tối thì ghi `9h tối` hoặc `21h`.
  - Thời điểm tính ra đã qua: lùi sang lần kế tiếp và phần xem trước ghi rõ ngày giờ thật sẽ nhắc.
  - Không có cả ngày lẫn giờ: không đặt; phần xem trước ghi "Thêm ngày hoặc giờ, ví dụ: mai 9h".
- Không bao giờ báo lỗi chung chung. Chữ nào không hiểu là ngày giờ thì coi là nội dung.

Đến giờ: thông báo có tiếng, nội dung lời nhắc, hai nút **Xong** và **Hoãn 10 phút**. Lời nhắc
được lưu trong máy và hẹn lại sau khi khởi động máy (không cần root, không cần Vector). Lời nhắc
quá giờ trong lúc máy tắt thì báo ngay khi máy lên.

### 5.7 Xử lý lỗi

- Một nguồn tìm kiếm lỗi hoặc chậm: bỏ qua nguồn đó cho lần gõ ấy, các nguồn khác vẫn hiện.
- Lệnh root thất bại: hiện đúng thông báo lỗi của lệnh, không đổi trạng thái hiển thị.
- Mở kết quả thất bại (app đã gỡ, file đã mất): báo ngắn, bỏ mục đó khỏi danh sách.

## 6. Kiểm thử

- Test tự động (chạy trên máy build): bộ phân tích ngày giờ (bảng ví dụ tiếng Việt và tiếng Anh,
  có cố định "bây giờ"), so khớp mờ và bỏ dấu, xếp hạng.
- Kiểm tay trên máy thật, theo danh sách: hook (vuốt ở chỗ trống, trên icon, trên widget, từ mép
  trên, trong ngăn ứng dụng, trong app khác), từng nguồn tìm kiếm, từng thao tác nhấn giữ trên một
  app thử, lời nhắc (đặt, nhắc đúng giờ, Hoãn, Xong, sống qua khởi động máy), màn hình trong và
  ngoài, gập mở.

## 7. Thứ tự làm

1. Khung app + màn hình tìm kiếm + nguồn App. Mở bằng icon. Kiểm chứng `su` từ app ngay ở bước
   này (mục 9).
2. Hook, gộp vào cùng APK; gỡ bản thử `dev.spike.swipehook`.
3. Nguồn Setting, Danh bạ, File, Tin nhắn; xếp hạng theo tần suất.
4. Nhấn giữ + thao tác root.
5. `/remind`.

Mỗi bước xong là cài lên máy dùng được.

## 8. Để người build quyết

Hình thức giao diện, trọng số chấm điểm, số dòng mỗi nguồn, cách lưu trữ (kho lời nhắc, bộ đếm
tần suất), danh sách cụ thể các trang cài đặt, cách giữ app mở nhanh, cấu trúc gói và lớp, thư viện
dùng thêm nếu thật cần.

## 9. Rủi ro còn mở

- **`su` từ app: đã kiểm 2026-12-05, không chạy.** Sau khi chủ máy báo đã cấp quyền cho Foldbar
  trong KernelSU, app gọi `su -c id` vẫn nhận `Cannot run program "su": No such file or directory`
  (máy không có `/system/bin/su` cho app; `su` từ adb shell cũng vậy). Theo quyết định của chủ máy
  (2026-12-05) mục 5.5 chạy đường không-root: Gỡ app mở hộp thoại gỡ của hệ thống, Thông tin ứng
  dụng mở trang của hệ thống, Disable và Xoá data hiện mờ kèm lý do. App hỏi lại `su` mỗi lần mở
  menu, nên nếu sau này `su` dùng được thì các mục đó tự sáng lên, không cần sửa code. Không mở rộng
  hook sang `system_server` hay tìm đường root khác trong bản này.
- **Bổ sung của chủ máy khi build (2026-12-05):** kết quả có icon; App luôn đứng trước mọi nguồn
  khác, app mở nhiều lên trước; dòng đầu được chọn sẵn và Enter mở dòng đang chọn; phím mũi tên
  lên/xuống và Tab đổi dòng chọn.
- **Hook có thể bắt nhầm.** Mới thử bằng cú vuốt giả lập và chủ máy thử tay thấy ổn; chưa rà hết
  các chỗ launcher gọi `onStatusBarTouchEvent`.
- **Cập nhật One UI Home** có thể đổi đường xử lý cử chỉ. Khi đó hook im lặng, app vẫn mở bằng icon.
- **Sau mỗi lần khởi động máy** phải Soft reboot trong KernelSU thì hook và root mới có.
