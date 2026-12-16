package com.developerphil.adbidea.adb

import com.developerphil.adbidea.ObjectGraph
import com.developerphil.adbidea.adb.DeviceResult.SuccessfulDeviceResult
import com.developerphil.adbidea.adb.command.*
import com.developerphil.adbidea.adb.command.SvcCommand.MOBILE
import com.developerphil.adbidea.adb.command.SvcCommand.WIFI
import com.developerphil.adbidea.ui.NotificationHelper
import com.google.common.util.concurrent.ThreadFactoryBuilder
import com.intellij.openapi.project.Project
import java.util.concurrent.Executors

object AdbFacade {
    private val EXECUTOR = Executors.newCachedThreadPool(ThreadFactoryBuilder().setNameFormat("AdbIdea-%d").build())

    fun uninstall(project: Project) = executeOnDevice(project, UninstallCommand())
    fun kill(project: Project) = executeOnDevice(project, KillCommand())
    fun grantPermissions(project: Project) = executeOnDevice(project, GrantPermissionsCommand())
    fun revokePermissions(project: Project) = executeOnDevice(project, RevokePermissionsCommand())
    fun revokePermissionsAndRestart(project: Project) = executeOnDevice(project, RevokePermissionsAndRestartCommand())
    fun startDefaultActivity(project: Project) = executeOnDevice(project, StartDefaultActivityCommand(false))
    fun startDefaultActivityWithDebugger(project: Project) = executeOnDevice(project, StartDefaultActivityCommand(true))
    fun restartDefaultActivity(project: Project) = executeOnDevice(project, RestartPackageCommand())
    fun restartDefaultActivityWithDebugger(project: Project) =
        executeOnDevice(project, CommandList(KillCommand(), StartDefaultActivityCommand(true)))

    fun clearData(project: Project) = executeOnDevice(project, ClearDataCommand())
    fun clearDataAndRestart(project: Project) = executeOnDevice(project, ClearDataAndRestartCommand())
    fun clearDataAndRestartWithDebugger(project: Project) =
        executeOnDevice(project, ClearDataAndRestartWithDebuggerCommand())

    fun enableWifi(project: Project) = executeOnDevice(project, ToggleSvcCommand(WIFI, true), needsApp = false)
    fun disableWifi(project: Project) = executeOnDevice(project, ToggleSvcCommand(WIFI, false), needsApp = false)
    fun enableMobile(project: Project) = executeOnDevice(project, ToggleSvcCommand(MOBILE, true), needsApp = false)
    fun disableMobile(project: Project) = executeOnDevice(project, ToggleSvcCommand(MOBILE, false), needsApp = false)

    fun navigateToResumedActivity(project: Project) = executeOnDevice(project, NavigateToResumedActivityCommand())

    fun openDeveloperOptions(project: Project) = executeOnDevice(project, OpenDeveloperOptionsCommand(), needsApp = false)

    private fun executeOnDevice(project: Project, runnable: Command, needsApp: Boolean = true) {
        if (needsApp && AdbUtil.isGradleSyncInProgress(project)) {
            NotificationHelper.error("Gradle sync is in progress")
            return
        }

        val objectGraph = project.getService(ObjectGraph::class.java)
        when (val result = objectGraph.deviceResultFetcher.fetch(needsApp)) {
            is SuccessfulDeviceResult -> {
                result.devices.forEach { device ->
                    EXECUTOR.submit {
                        if (needsApp && result.facet == null) {
                            val found = runCatching { AdbUtil.isAppInstalled(device, result.packageName) }
                            if (found.getOrNull() != true) {
                                NotificationHelper.error(
                                    if (found.isFailure) "Could not verify the installed Flutter app on the selected device."
                                    else "The selected Flutter app is not installed on the device."
                                )
                                return@submit
                            }
                        }
                        runnable.run(
                            CommandContext(
                                project = project,
                                device = device,
                                facet = result.facet,
                                packageName = result.packageName,
                                coroutineScope = objectGraph.projectScope
                            )
                        )
                    }
                }
            }

            is DeviceResult.Cancelled -> Unit
            is DeviceResult.DeviceNotFound, null -> NotificationHelper.error("No device found")
        }
    }
}
