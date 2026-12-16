package com.developerphil.adbidea.adb.command

import com.android.ddmlib.IDevice
import com.developerphil.adbidea.adb.command.receiver.GenericReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.TimeUnit

class UninstallCommandTest {
    private val app = "com.example.uninstalltest"

    @Test fun successUsesSelectedDeviceShell() {
        assertNull(uninstallPackageOnDevice(device("  Success  ", ""), app))
    }

    @Test fun failurePreservesPackageManagerReason() {
        val failure = "Failure [DELETE_FAILED_DEVICE_POLICY_MANAGER]"
        assertEquals(failure, uninstallPackageOnDevice(device(failure), app))
        assertEquals(failure, uninstallPackageOnDevice(device(failure, "Success"), app))
    }

    @Test fun missingConfirmationIsNotSuccess() {
        assertEquals("Android did not confirm the uninstall", uninstallPackageOnDevice(device(""), app))
    }

    @Test fun invalidApplicationIdDoesNotReachShell() {
        assertThrows(IllegalArgumentException::class.java) {
            uninstallPackageOnDevice(device(), "com.example.app; unexpected")
        }
    }

    private fun device(vararg lines: String): IDevice =
        Proxy.newProxyInstance(IDevice::class.java.classLoader, arrayOf(IDevice::class.java)) { _, method, args ->
            assertEquals("executeShellCommand", method.name)
            assertEquals("pm uninstall $app", args[0])
            assertEquals(30L, args[2])
            assertEquals(TimeUnit.SECONDS, args[3])
            (args[1] as GenericReceiver).processNewLines(arrayOf(*lines))
            null
        } as IDevice
}
