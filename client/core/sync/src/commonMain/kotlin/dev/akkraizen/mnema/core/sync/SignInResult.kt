package dev.akkraizen.mnema.core.sync

class SignInResult(val deviceId: String, val token: String?) {
    override fun toString(): String = "SignInResult(deviceId=$deviceId, approved=${token != null})"
}
