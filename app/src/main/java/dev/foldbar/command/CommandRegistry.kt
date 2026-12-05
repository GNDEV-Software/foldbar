package dev.foldbar.command

class CommandRegistry(private val commands: List<Command>) {
    fun isCommandInput(text: String): Boolean = text.startsWith("/")

    /** "/" lists every command, "/re" those whose name starts with "re". */
    fun suggestions(text: String): List<Command> {
        if (!isCommandInput(text)) return emptyList()
        val typed = text.drop(1).substringBefore(' ').lowercase()
        return commands.filter { it.name.startsWith(typed) }
    }

    /** "/remind a b" -> (remind, "a b"). Null unless the full command name was typed. */
    fun resolve(text: String): Pair<Command, String>? {
        if (!isCommandInput(text)) return null
        val body = text.drop(1)
        val name = body.substringBefore(' ').lowercase()
        val command = commands.firstOrNull { it.name == name } ?: return null
        return command to body.substringAfter(' ', "").trim()
    }
}
