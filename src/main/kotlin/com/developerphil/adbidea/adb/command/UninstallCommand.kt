package com.developerphil.adbidea.adb.command

import com.android.ddmlib.IDevice
import com.developerphil.adbidea.adb.command.receiver.GenericReceiver
import com.developerphil.adbidea.ui.NotificationHelper.error
import com.developerphil.adbidea.ui.NotificationHelper.info
import com.intellij.openapi.util.text.StringUtil
import java.util.concurrent.TimeUnit

class UninstallCommand : Command {
    override fun run(context: CommandContext): Boolean = with(context) {
        val app = StringUtil.escapeXmlEntities(packageName)
        val target = StringUtil.escapeXmlEntities(device.name)
        try {
            val failure = uninstallPackageOnDevice(device, packageName)
            if (failure == null) {
                info("<b>$app</b> uninstalled on $target")
                return true
            }
            error("Could not uninstall <b>$app</b> on $target: ${StringUtil.escapeXmlEntities(failure)}")
        } catch (e: Exception) {
            val detail = StringUtil.escapeXmlEntities(e.message ?: e.javaClass.simpleName)
            error("Could not uninstall <b>$app</b> on $target: $detail")
        }
        false
    }
}

// New Android Studio releases removed IDevice.uninstallPackage. Use the same
// package-manager command over the existing device shell on both old and new IDEs.
internal fun uninstallPackageOnDevice(device: IDevice, packageName: String): String? {
    require(androidPackageName.matches(packageName)) { "Invalid Android application ID" }
    val receiver = GenericReceiver()
    device.executeShellCommand("pm uninstall $packageName", receiver, 30L, TimeUnit.SECONDS)
    val response = receiver.adbOutputLines.map(String::trim).filter(String::isNotEmpty)
    if (response.lastOrNull() == "Success" &&
        response.none { it.startsWith("Failure") || it.startsWith("Error") || it.contains("Exception") }) {
        return null
    }
    return response.lastOrNull { it != "Success" }?.take(240)
        ?: "Android did not confirm the uninstall"
}

private val androidPackageName = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
