package dev.foldbar.root

import dev.foldbar.core.text.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

data class RootResult(val ok: Boolean, val output: String)

/** Runs one command through `su`. Never throws: every failure comes back as ok = false. */
object RootShell {
    suspend fun run(command: String, timeoutMs: Long = 10_000): RootResult = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder(su(), "-c", command).redirectErrorStream(true).start()
            process.outputStream.close()
            var text = ""
            val reader = thread { text = runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("") }
            if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                return@withContext RootResult(false, tr("Hết thời gian chờ lệnh root", "The root command timed out"))
            }
            reader.join(1_000)
            RootResult(process.exitValue() == 0, text.trim())
        } catch (e: Exception) {
            RootResult(false, e.message ?: e.javaClass.simpleName)
        }
    }

    /**
     * KernelSU serves su at this path only to apps it has granted, without a file behind it, so a
     * PATH lookup of plain "su" fails; the full path works. Other root solutions place a real file.
     */
    private fun su(): String = SU_PATHS.firstOrNull { java.io.File(it).exists() } ?: "/system/bin/su"

    private val SU_PATHS = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su")

    suspend fun available(): Boolean = run("id", 5_000).let { it.ok && it.output.contains("uid=0") }
}
