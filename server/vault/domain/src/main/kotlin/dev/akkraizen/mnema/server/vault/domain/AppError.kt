package dev.akkraizen.mnema.server.vault.domain

sealed class AppError(val code: String) : RuntimeException(code) {
    class Unauthorized : AppError("unauthorized")

    class Forbidden : AppError("forbidden")

    class NotFound : AppError("not_found")

    class AlreadySetUp : AppError("already_set_up")

    class NotSetUp : AppError("not_set_up")

    class StaleHeader : AppError("stale_header")

    class Invalid : AppError("invalid")

    class SecondFactorRequired : AppError("second_factor_required")

    class SecondFactorInvalid : AppError("second_factor_invalid")
}
