package dev.akkraizen.mnema.infra.browserinstall

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg

class JnaWindowsRegistry : WindowsRegistry {
    override fun readString(hive: RegistryHive, path: String, name: String): String? = try {
        if (Advapi32Util.registryValueExists(root(hive), path, name)) Advapi32Util.registryGetStringValue(root(hive), path, name) else null
    } catch (error: Win32Exception) {
        null
    }

    override fun subkeys(hive: RegistryHive, path: String): List<String> = try {
        if (Advapi32Util.registryKeyExists(root(hive), path)) Advapi32Util.registryGetKeys(root(hive), path).toList() else emptyList()
    } catch (error: Win32Exception) {
        emptyList()
    }

    override fun writeDefault(hive: RegistryHive, path: String, value: String) {
        Advapi32Util.registryCreateKey(root(hive), path)
        Advapi32Util.registrySetStringValue(root(hive), path, WindowsRegistry.DEFAULT_VALUE, value)
    }

    override fun deleteKey(hive: RegistryHive, path: String) {
        if (Advapi32Util.registryKeyExists(root(hive), path)) Advapi32Util.registryDeleteKey(root(hive), path)
    }

    private fun root(hive: RegistryHive): WinReg.HKEY = when (hive) {
        RegistryHive.CURRENT_USER -> WinReg.HKEY_CURRENT_USER
        RegistryHive.LOCAL_MACHINE -> WinReg.HKEY_LOCAL_MACHINE
    }
}
