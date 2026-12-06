package dev.foldbar.search

import android.provider.Settings
import dev.foldbar.core.search.FuzzyMatcher
import dev.foldbar.core.search.Target

data class SettingEntry(
    val id: String,
    val labelVi: String,
    val labelEn: String,
    val keywords: List<String>,
    val target: Target.SettingPage,
)

/** Hand-written list of settings pages reachable through public intent actions. */
object SettingsCatalog {
    private fun e(id: String, vi: String, en: String, action: String, vararg keywords: String) =
        SettingEntry(id, vi, en, keywords.toList(), Target.SettingPage(action))

    val entries: List<SettingEntry> = listOf(
        e("wifi", "Wi-Fi", "Wi-Fi", Settings.ACTION_WIFI_SETTINGS, "wlan", "mạng không dây"),
        e("bluetooth", "Bluetooth", "Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS, "tai nghe", "ghép đôi"),
        e("mobile_data", "Mạng di động", "Mobile networks", Settings.ACTION_DATA_ROAMING_SETTINGS, "dữ liệu di động", "4g", "5g", "data", "sim", "chuyển vùng"),
        e("data_usage", "Sử dụng dữ liệu", "Data usage", Settings.ACTION_DATA_USAGE_SETTINGS, "dung lượng mạng"),
        e("airplane", "Chế độ máy bay", "Airplane mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS, "flight mode"),
        e("nfc", "NFC", "NFC", Settings.ACTION_NFC_SETTINGS, "thanh toán không tiếp xúc"),
        e("hotspot", "Điểm truy cập di động", "Mobile hotspot", "android.settings.TETHER_SETTINGS", "phát wifi", "tethering", "chia sẻ kết nối"),
        e("vpn", "VPN", "VPN", Settings.ACTION_VPN_SETTINGS),
        e("cast", "Truyền màn hình", "Cast", Settings.ACTION_CAST_SETTINGS, "smart view", "chiếu màn hình"),
        e("display", "Màn hình", "Display", Settings.ACTION_DISPLAY_SETTINGS, "độ sáng", "brightness", "cỡ chữ", "font"),
        e("dark_mode", "Chế độ tối", "Dark mode", "android.settings.DARK_THEME_SETTINGS", "dark theme", "nền tối"),
        e("sound", "Âm thanh và rung", "Sound", Settings.ACTION_SOUND_SETTINGS, "âm lượng", "volume", "nhạc chuông", "ringtone"),
        e("dnd", "Không làm phiền", "Do not disturb", "android.settings.ZEN_MODE_SETTINGS", "dnd", "im lặng"),
        e("notifications", "Thông báo", "Notifications", "android.settings.ALL_APPS_NOTIFICATION_SETTINGS"),
        e("battery", "Pin", "Battery", "android.intent.action.POWER_USAGE_SUMMARY", "tiết kiệm pin", "sạc", "power"),
        e("battery_saver", "Tiết kiệm pin", "Battery saver", Settings.ACTION_BATTERY_SAVER_SETTINGS, "power saving"),
        e("storage", "Bộ nhớ lưu trữ", "Storage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "dung lượng", "lưu trữ"),
        e("apps", "Ứng dụng", "Apps", Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, "quản lý ứng dụng", "application"),
        e("default_apps", "Ứng dụng mặc định", "Default apps", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, "trình duyệt mặc định"),
        e("location", "Vị trí", "Location", Settings.ACTION_LOCATION_SOURCE_SETTINGS, "gps", "định vị"),
        e("security", "Bảo mật", "Security", Settings.ACTION_SECURITY_SETTINGS, "khoá màn hình", "vân tay", "mật khẩu", "lock screen"),
        e("privacy", "Quyền riêng tư", "Privacy", Settings.ACTION_PRIVACY_SETTINGS, "quyền ứng dụng", "permission"),
        e("accounts", "Tài khoản và sao lưu", "Accounts", Settings.ACTION_SYNC_SETTINGS, "đồng bộ", "sync", "google", "samsung account"),
        e("language_keyboard", "Bàn phím", "Keyboard", Settings.ACTION_INPUT_METHOD_SETTINGS, "ngôn ngữ và bàn phím", "nhập liệu", "input method"),
        e("language", "Ngôn ngữ", "Language", Settings.ACTION_LOCALE_SETTINGS, "locale", "tiếng việt", "english"),
        e("date_time", "Ngày và giờ", "Date and time", Settings.ACTION_DATE_SETTINGS, "múi giờ", "timezone", "đồng hồ"),
        e("accessibility", "Hỗ trợ", "Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS, "trợ năng", "talkback"),
        e("developer", "Tùy chọn nhà phát triển", "Developer options", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "gỡ lỗi usb", "usb debugging", "adb"),
        e("about", "Thông tin điện thoại", "About phone", Settings.ACTION_DEVICE_INFO_SETTINGS, "phiên bản", "imei", "số model", "version"),
        e("update", "Cập nhật phần mềm", "Software update", "android.settings.SYSTEM_UPDATE_SETTINGS", "firmware", "one ui"),
        e("print", "In", "Printing", Settings.ACTION_PRINT_SETTINGS, "máy in", "printer"),
    )

    /** Best score of the query against both labels and every keyword. */
    /**
     * The result row for [entry], labelled in the app's language only. Both languages still match a
     * search (see [score]); showing the other one as a subtitle read as a stray foreign description.
     */
    fun result(entry: SettingEntry, score: Int, english: Boolean) = dev.foldbar.core.search.SearchResult(
        key = "setting:${entry.id}",
        source = dev.foldbar.core.search.Source.SETTING,
        title = if (english) entry.labelEn else entry.labelVi,
        score = score,
        target = entry.target,
    )

    fun score(query: String, entry: SettingEntry): Int? =
        (listOf(entry.labelVi, entry.labelEn) + entry.keywords)
            .mapNotNull { FuzzyMatcher.score(query, it) }
            .maxOrNull()
}
