package com.developerphil.adbidea.adb.command

import com.developerphil.adbidea.adb.command.receiver.GenericReceiver
import com.developerphil.adbidea.ui.NotificationHelper.error
import com.intellij.openapi.project.DumbService
import com.intellij.psi.JavaPsiFacade
import com.intellij.psi.search.GlobalSearchScope
import java.util.concurrent.TimeUnit

class NavigateToResumedActivityCommand : Command {
    override fun run(context: CommandContext): Boolean = with(context) {
        val receiver = GenericReceiver()
        val activity = try {
            device.executeShellCommand("dumpsys activity activities", receiver, 15L, TimeUnit.SECONDS)
            findResumedActivity(receiver.adbOutputLines, packageName)
        } catch (_: Exception) {
            error("Could not read the device's resumed activity.")
            return false
        }
        if (activity == null) {
            error("No resumed activity for the selected app. Open the app on the device and try again.")
            return false
        }

        DumbService.getInstance(project).smartInvokeLater({
            val match = JavaPsiFacade.getInstance(project)
                .findClass(activity, GlobalSearchScope.projectScope(project))
            if (match?.canNavigate() == true) {
                match.navigate(true)
            } else {
                error("Could not find the resumed activity class in this project.")
            }
        })
        true
    }
}

private val resumedActivity = Regex(
    """^\s*(topResumedActivity|mResumedActivity|ResumedActivity)\s*[:=]\s*ActivityRecord\{[^}]*?\s+u\d+\s+([\w.]+)/([\w.$]+)(?=\s|})"""
)

internal fun findResumedActivity(lines: List<String>, packageName: String): String? =
    lines.asSequence()
        .mapNotNull(resumedActivity::find)
        .filter { it.groupValues[2] == packageName }
        .minByOrNull { if (it.groupValues[1] == "topResumedActivity") 0 else 1 }
        ?.let {
            val name = it.groupValues[3]
            if (name.startsWith(".")) packageName + name else name
        }
