package dev.akkraizen.mnema.server.vault.domain

import java.security.MessageDigest

class AuthService(
    private val accounts: AccountRepository,
    private val devices: DeviceRepository,
    private val sessions: SessionRepository,
    private val hasher: SecretHasher,
    private val tokens: TokenFactory,
    private val clock: Clock,
    private val secondFactor: SecondFactorService,
    setupToken: String?,
    private val alerts: SecurityAlerts? = null,
) {
    private val setupTokenBytes = setupToken?.takeIf { it.isNotBlank() }?.encodeToByteArray()

    suspend fun setup(token: String, authKey: ByteArray, header: ByteArray, prelogin: Prelogin, deviceName: String): SignInOutcome.Approved {
        val expected = setupTokenBytes ?: throw AppError.Forbidden()
        if (!MessageDigest.isEqual(expected, token.encodeToByteArray())) throw AppError.Forbidden()
        requireValidKey(authKey)
        val account = Account(hasher.hash(authKey), prelogin, StoredHeader(header, FIRST_REVISION))
        if (!accounts.create(account)) throw AppError.AlreadySetUp()
        val device = newDevice(deviceName, approved = true)
        return openSession(device.id)
    }

    suspend fun signIn(authKey: ByteArray, deviceName: String, deviceId: String?, secondFactorCode: String? = null): SignInOutcome {
        val account = accounts.find() ?: throw AppError.NotSetUp()
        if (!hasher.verify(account.authHash, authKey)) {
            alerts?.raise(SecurityAlert.SIGN_IN_FAILED)
            throw AppError.Unauthorized()
        }
        try {
            secondFactor.check(secondFactorCode)
        } catch (error: AppError.SecondFactorInvalid) {
            alerts?.raise(SecurityAlert.SIGN_IN_FAILED)
            throw error
        }
        val existing = deviceId?.let { devices.find(it) }
        val device = existing ?: newDevice(deviceName, approved = false)
        if (!device.approved) {
            if (existing == null) alerts?.raise(SecurityAlert.DEVICE_WAITING)
            return SignInOutcome.Pending(device.id)
        }
        devices.touch(device.id, clock.nowMillis())
        return openSession(device.id)
    }

    suspend fun authenticate(token: String): String {
        val deviceId = sessions.deviceFor(tokens.digest(token)) ?: throw AppError.Unauthorized()
        val device = devices.find(deviceId) ?: throw AppError.Unauthorized()
        if (!device.approved) throw AppError.Unauthorized()
        devices.touch(deviceId, clock.nowMillis())
        return deviceId
    }

    suspend fun signOut(token: String) = sessions.revoke(tokens.digest(token))

    suspend fun devices(): List<Device> = devices.all().sortedBy { it.createdAtMillis }

    suspend fun approve(deviceId: String) {
        if (!devices.approve(deviceId)) throw AppError.NotFound()
    }

    suspend fun revoke(currentDeviceId: String, deviceId: String) {
        if (currentDeviceId == deviceId) throw AppError.Invalid()
        if (!devices.delete(deviceId)) throw AppError.NotFound()
    }

    private suspend fun newDevice(name: String, approved: Boolean): Device {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_DEVICE_NAME_LENGTH) throw AppError.Invalid()
        val now = clock.nowMillis()
        val device = Device(tokens.newDeviceId(), trimmed, approved, now, now)
        devices.create(device)
        return device
    }

    private suspend fun openSession(deviceId: String): SignInOutcome.Approved {
        val token = tokens.newToken()
        sessions.create(tokens.digest(token), deviceId, clock.nowMillis())
        return SignInOutcome.Approved(deviceId, token)
    }

    companion object {
        const val FIRST_REVISION = 1L
        const val AUTH_KEY_SIZE = 32
        const val MAX_DEVICE_NAME_LENGTH = 100

        fun requireValidKey(key: ByteArray) {
            if (key.size != AUTH_KEY_SIZE) throw AppError.Invalid()
        }
    }
}
