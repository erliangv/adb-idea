package com.developerphil.adbidea.adb.command

import com.developerphil.adbidea.adb.command.receiver.GenericReceiver
import com.developerphil.adbidea.ui.NotificationHelper.error
import java.util.concurrent.TimeUnit

class OpenDeveloperOptionsCommand : Command {
    override fun run(context: CommandContext): Boolean = with(context) {
        val receiver = GenericReceiver()
        try {
            device.executeShellCommand(
                "am start -W -a android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
                receiver, 15L, TimeUnit.SECONDS
            )
            if (developerOptionsOpened(receiver.adbOutputLines)) return true
        } catch (_: Exception) {
            // Use the same user-facing message for unsupported devices and shell failures.
        }
        error("Could not open Developer Options on the device. Check that Developer Options is enabled.")
        false
    }
}

internal fun developerOptionsOpened(lines: List<String>): Boolean =
    lines.any { it.trim() == "Status: ok" } &&
        lines.none { it.trimStart().startsWith("Error:") || it.trimStart().startsWith("Exception") }
