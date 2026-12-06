package dev.foldbar.command

import java.time.LocalDateTime

data class CommandPreview(
    val title: String,
    val subtitle: String?,
    val canRun: Boolean,
    /** Short word shown in front of the row; null for the reminder wording. */
    val label: String? = null,
)

/** A "/name arguments" command typed into the search field. */
interface Command {
    /** Without the slash, e.g. "remind". */
    val name: String

    /** Shown while the command has no arguments yet. */
    val hint: String

    /** False for a command that runs bare, like "/flash". */
    val needsArgs: Boolean get() = true

    fun preview(args: String, now: LocalDateTime): CommandPreview

    /** Returns true when it ran and the panel should close. */
    fun run(args: String, now: LocalDateTime): Boolean
}
