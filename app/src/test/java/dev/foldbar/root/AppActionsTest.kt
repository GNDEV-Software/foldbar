package dev.foldbar.root

import dev.foldbar.root.AppAction.CLEAR_DATA
import dev.foldbar.root.AppAction.DISABLE
import dev.foldbar.root.AppAction.ENABLE
import dev.foldbar.root.AppAction.INFO
import dev.foldbar.root.AppAction.UNINSTALL
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppActionsTest {
    private val ran = mutableListOf<String>()
    private val a = AppActions({ ran += it; RootResult(true, "") }, setOf("dev.foldbar", "com.android.systemui"))

    @Test
    fun buildsPmCommands() {
        assertEquals("pm disable-user --user 0 com.x", a.command(DISABLE, "com.x", false))
        assertEquals("pm enable com.x", a.command(ENABLE, "com.x", false))
        assertEquals("pm uninstall com.x", a.command(UNINSTALL, "com.x", false))
        assertEquals("pm uninstall --user 0 com.x", a.command(UNINSTALL, "com.x", true))
        assertEquals("pm clear com.x", a.command(CLEAR_DATA, "com.x", false))
        assertNull(a.command(INFO, "com.x", false))
    }

    @Test
    fun rejectsPackageNamesThatAreNotPackageNames() {
        assertFailsWith<IllegalArgumentException> { a.command(DISABLE, "com.x; rm -rf /", false) }
        assertFailsWith<IllegalArgumentException> { a.command(CLEAR_DATA, "", false) }
        assertFailsWith<IllegalArgumentException> { a.command(UNINSTALL, "com.x\$(id)", false) }
    }

    @Test
    fun protectedAppsOfferOnlyInfo() {
        val p = a.available("com.android.systemui", disabled = false, rootAvailable = true)
        assertEquals(Availability.Enabled, p[INFO])
        assertEquals(Availability.Hidden, p[DISABLE])
        assertEquals(Availability.Hidden, p[UNINSTALL])
        assertEquals(Availability.Hidden, p[CLEAR_DATA])
    }

    @Test
    fun withoutRootUninstallUsesSystemDialogAndTheRestIsGreyed() {
        val n = a.available("com.x", disabled = false, rootAvailable = false)
        assertEquals(Availability.SystemDialog, n[UNINSTALL])
        assertTrue(n[DISABLE] is Availability.Greyed)
        assertTrue(n[CLEAR_DATA] is Availability.Greyed)
    }

    @Test
    fun disabledAppOffersEnableInsteadOfDisable() {
        val d = a.available("com.x", disabled = true, rootAvailable = true)
        assertEquals(Availability.Enabled, d[ENABLE])
        assertEquals(Availability.Hidden, d[DISABLE])
    }

    @Test
    fun performRunsTheCommandThroughTheShell() = runTest {
        assertTrue(a.perform(CLEAR_DATA, "com.x", false).ok)
        assertEquals(listOf("pm clear com.x"), ran)
    }

    @Test
    fun performRefusesProtectedPackagesWithoutTouchingTheShell() = runTest {
        assertFalse(a.perform(UNINSTALL, "com.android.systemui", true).ok)
        assertFalse(a.perform(DISABLE, "bad name", false).ok)
        assertTrue(ran.isEmpty())
    }
}
