package com.developerphil.adbidea.adb

import com.android.ddmlib.IDevice
import com.android.tools.idea.insights.isAndroidApp
import com.android.tools.idea.model.AndroidModel
import com.android.tools.idea.projectsystem.gradle.getHolderModule
import com.android.tools.idea.util.androidFacet
import com.developerphil.adbidea.adb.DeviceResult.DeviceNotFound
import com.developerphil.adbidea.adb.DeviceResult.SuccessfulDeviceResult
import com.developerphil.adbidea.compatibility.BackwardCompatibleGetter
import com.developerphil.adbidea.ui.DeviceChooserDialog
import com.developerphil.adbidea.ui.ModuleChooserDialogHelper
import com.developerphil.adbidea.ui.NotificationHelper
import com.intellij.facet.ProjectFacetManager
import com.intellij.openapi.module.Module
import com.intellij.openapi.module.impl.ModuleImpl
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import java.nio.file.Path
import org.jetbrains.android.facet.AndroidFacet
import org.joor.Reflect


class DeviceResultFetcher(
    private val project: Project,
    private val useSameDevicesHelper: UseSameDevicesHelper,
    private val bridge: Bridge
) {

    fun fetch(needsApp: Boolean = true): DeviceResult? {
        val facets = ProjectFacetManager.getInstance(project).getFacets(AndroidFacet.ID)
        val appFacets = getAppFacets(facets)
        val facet = when {
            appFacets.size > 1 -> ModuleChooserDialogHelper.showDialogForFacets(project, appFacets)
                ?: return DeviceResult.Cancelled
            else -> appFacets.singleOrNull()
        }
        val nativePackage = facet?.let(AndroidModel::get)?.applicationId
        if (facet != null && !nativePackage.isNullOrBlank()) {
            if (!bridge.isReady()) return unavailable("No Android SDK configured")
            val remembered = useSameDevicesHelper.getRememberedDevices()
            if (remembered.isNotEmpty()) return SuccessfulDeviceResult(remembered, facet, nativePackage)
            val devices = bridge.connectedDevices()
            return when (devices.size) {
                0 -> DeviceNotFound
                1 -> SuccessfulDeviceResult(devices, facet, nativePackage)
                else -> showDeviceChooserDialog(facet, nativePackage)
            }
        }
        return if (needsApp) fetchFlutterTarget() else fetchDeviceOnly()
    }

    private fun fetchFlutterTarget(): DeviceResult {
        val root = project.basePath?.let(Path::of) ?: return DeviceNotFound
        if (!isFlutterAndroidRoot(root)) return DeviceNotFound
        val targets = findFlutterApkTargets(root)
        if (!bridge.isReady()) return unavailable("No Android SDK configured")
        val devices = bridge.connectedDevices().filter { it.isOnline }
        if (devices.isEmpty()) return DeviceNotFound

        // The resolved model wins above. A single built application ID (even if
        // debug and release share it) or an unambiguous literal needs no dialog.
        val distinctIds = targets.map { it.applicationId }.distinct()
        val appId = when {
            distinctIds.size == 1 -> distinctIds.single()
            distinctIds.size > 1 -> {
                val index = choose("Select the Flutter app for this ADB action", targets.map { it.toString() })
                targets.getOrNull(index)?.applicationId ?: return DeviceResult.Cancelled
            }
            else -> flutterApplicationIdHint(root) ?: Messages.showInputDialog(
                project,
                "Enter the exact application ID of the Flutter app already installed on the device.",
                "ADB Idea: Flutter App", null
            )?.trim() ?: return DeviceResult.Cancelled
        }
        if (!isAndroidApplicationId(appId)) return unavailable("Enter a valid Android application ID.")
        val device = pickDevice(devices) ?: return DeviceResult.Cancelled
        return SuccessfulDeviceResult(listOf(device), null, appId)
    }

    private fun fetchDeviceOnly(): DeviceResult {
        if (!bridge.isReady()) return unavailable("No Android SDK configured")
        val devices = bridge.connectedDevices().filter { it.isOnline }
        if (devices.isEmpty()) return DeviceNotFound
        val device = pickDevice(devices) ?: return DeviceResult.Cancelled
        return SuccessfulDeviceResult(listOf(device), null, "")
    }

    private fun pickDevice(devices: List<IDevice>): IDevice? =
        devices.singleOrNull()
            ?: devices.getOrNull(choose("Select the device", devices.map { "${it.name} (${it.serialNumber})" }))

    private fun choose(message: String, values: List<String>): Int =
        Messages.showChooseDialog(project, message, "ADB Idea", null, values.toTypedArray(), values.first())

    private fun unavailable(message: String): DeviceResult {
        NotificationHelper.error(message)
        return DeviceResult.Cancelled
    }

    private fun getAppFacets(facets: List<AndroidFacet>): List<AndroidFacet> =
        facets.map { HolderModuleGetter(it).get() }
            .filter { it.isAndroidApp }
            .mapNotNull { it.androidFacet }
            .distinct()

    // Can be removed after 242.23339
    class HolderModuleGetter(private val facet: AndroidFacet) : BackwardCompatibleGetter<Module>() {
        override fun getCurrentImplementation(): Module {
            return facet.module.getHolderModule()
        }

        override fun getPreviousImplementation(): Module {
            return Reflect.onClass("com.android.tools.idea.projectsystem.ModuleSystemUtil")
                .call("getHolderModule", facet.module).get<ModuleImpl>()
        }
    }


    private fun showDeviceChooserDialog(facet: AndroidFacet, packageName: String): DeviceResult {
        val chooser = DeviceChooserDialog(facet)
        chooser.show()

        if (chooser.exitCode != DialogWrapper.OK_EXIT_CODE) {
            return DeviceResult.Cancelled
        }


        val selectedDevices = chooser.selectedDevices

        if (chooser.useSameDevices()) {
            useSameDevicesHelper.rememberDevices()
        }

        if (selectedDevices.isEmpty()) {
            return DeviceResult.Cancelled
        }

        return SuccessfulDeviceResult(selectedDevices.asList(), facet, packageName)
    }
}


sealed class DeviceResult {
    data class SuccessfulDeviceResult(
        val devices: List<IDevice>,
        val facet: AndroidFacet?,
        val packageName: String
    ) : DeviceResult()

    data object Cancelled : DeviceResult()
    data object DeviceNotFound : DeviceResult()
}