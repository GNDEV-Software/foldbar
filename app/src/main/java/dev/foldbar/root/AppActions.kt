package dev.foldbar.root

import dev.foldbar.core.text.tr
enum class AppAction { INFO, DISABLE, ENABLE, UNINSTALL, CLEAR_DATA }

sealed interface Availability {
    data object Enabled : Availability
    data class Greyed(val reason: String) : Availability
    data object Hidden : Availability

    /** No root: hand over to Android's own uninstall dialog. */
    data object SystemDialog : Availability
}

class AppActions(
    private val shell: suspend (String) -> RootResult,
    private val protectedPackages: Set<String>,
) {
    fun isProtected(packageName: String): Boolean = packageName in protectedPackages

    /** The root shell command for an action, or null for INFO. Rejects anything that is not a package name. */
    fun command(action: AppAction, packageName: String, isSystemApp: Boolean): String? {
        require(PACKAGE_NAME.matches(packageName)) { "not a package name: $packageName" }
        return when (action) {
            AppAction.INFO -> null
            AppAction.DISABLE -> "pm disable-user --user 0 $packageName"
            AppAction.ENABLE -> "pm enable $packageName"
            AppAction.UNINSTALL -> if (isSystemApp) "pm uninstall --user 0 $packageName" else "pm uninstall $packageName"
            AppAction.CLEAR_DATA -> "pm clear $packageName"
        }
    }

    fun available(packageName: String, disabled: Boolean, rootAvailable: Boolean): Map<AppAction, Availability> {
        if (isProtected(packageName)) {
            return AppAction.entries.associateWith { if (it == AppAction.INFO) Availability.Enabled else Availability.Hidden }
        }
        val needsRoot = if (rootAvailable) Availability.Enabled else Availability.Greyed(NEEDS_ROOT)
        return mapOf(
            AppAction.INFO to Availability.Enabled,
            AppAction.DISABLE to if (disabled) Availability.Hidden else needsRoot,
            AppAction.ENABLE to if (disabled) needsRoot else Availability.Hidden,
            AppAction.UNINSTALL to if (rootAvailable) Availability.Enabled else Availability.SystemDialog,
            AppAction.CLEAR_DATA to needsRoot,
        )
    }

    suspend fun perform(action: AppAction, packageName: String, isSystemApp: Boolean): RootResult {
        if (isProtected(packageName)) return RootResult(false, tr("Ứng dụng này được bảo vệ", "This app is protected"))
        val command = try {
            command(action, packageName, isSystemApp)
        } catch (e: IllegalArgumentException) {
            return RootResult(false, tr("Tên gói không hợp lệ", "Invalid package name"))
        } ?: return RootResult(false, tr("Không có lệnh cho thao tác này", "No command for this action"))
        return shell(command)
    }

    companion object {
        val NEEDS_ROOT get() = tr("Cần quyền root (KernelSU)", "Root access (KernelSU) is needed")
        private val PACKAGE_NAME = Regex("^[A-Za-z0-9_.]+$")
    }
}
