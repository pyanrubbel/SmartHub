package com.pyanrubbel.smarthub

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RememberedBleStoreTest {
    @Test
    fun rememberedDeviceSurvivesStoreRecreationAndCanBeCleared() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val isolatedContext = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this

            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                super.getSharedPreferences("smarthub_ble_reconnect_instrumentation", mode)
        }
        val store = SecureAppStore(isolatedContext)
        try {
            store.clearRememberedBleAddress()
            store.saveRememberedBleAddress("a1:b2:c3:d4:e5:f6")
            assertEquals(
                "A1:B2:C3:D4:E5:F6",
                SecureAppStore(isolatedContext).loadRememberedBleAddress()
            )
            store.clearRememberedBleAddress()
            assertNull(SecureAppStore(isolatedContext).loadRememberedBleAddress())
        } finally {
            store.clearRememberedBleAddress()
        }
    }

    @Test
    fun permissionRecoveryRetriesRestoreWithoutOverridingManualDisconnect() {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val isolatedContext = object : ContextWrapper(target) {
            var bluetoothPermissionGranted = false

            override fun getApplicationContext(): Context = this

            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                super.getSharedPreferences("smarthub_ble_permission_instrumentation", mode)

            override fun checkPermission(permission: String, pid: Int, uid: Int): Int =
                if (permission == Manifest.permission.BLUETOOTH_CONNECT) {
                    if (bluetoothPermissionGranted) PackageManager.PERMISSION_GRANTED
                    else PackageManager.PERMISSION_DENIED
                } else {
                    super.checkPermission(permission, pid, uid)
                }

            override fun getSystemService(name: String): Any? =
                if (name == Context.BLUETOOTH_SERVICE) null else super.getSystemService(name)
        }
        val store = SecureAppStore(isolatedContext)
        SmartHubBleClient.release()
        try {
            store.saveRememberedBleAddress("a1:b2:c3:d4:e5:f6")
            SmartHubBleClient.restoreRememberedBleDevice(isolatedContext)
            assertEquals(
                "Bluetooth permission required; open BLE settings to reconnect",
                SmartHubBleClient.state.value.status
            )

            isolatedContext.bluetoothPermissionGranted = true
            SmartHubBleClient.restoreRememberedBleDevice(isolatedContext)
            assertEquals(
                "Bluetooth is unavailable on this phone",
                SmartHubBleClient.state.value.status
            )

            SmartHubBleClient.release()
            isolatedContext.bluetoothPermissionGranted = false
            SmartHubBleClient.restoreRememberedBleDevice(isolatedContext)
            SmartHubBleClient.disconnect()
            isolatedContext.bluetoothPermissionGranted = true
            SmartHubBleClient.restoreRememberedBleDevice(isolatedContext)
            assertEquals("Disconnected", SmartHubBleClient.state.value.status)
            assertNull(store.loadRememberedBleAddress())
        } finally {
            SmartHubBleClient.disconnect()
            SmartHubBleClient.release()
            store.clearRememberedBleAddress()
        }
    }
}
