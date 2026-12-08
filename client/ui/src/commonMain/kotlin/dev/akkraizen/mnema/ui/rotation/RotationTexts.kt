package dev.akkraizen.mnema.ui.rotation

import dev.akkraizen.mnema.core.model.DocumentKind
import dev.akkraizen.mnema.core.model.NumberKind
import dev.akkraizen.mnema.core.rotation.ExpiryKind
import dev.akkraizen.mnema.presentation.rotation.TelegramError
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource

internal val TelegramError.message: StringResource
    get() = when (this) {
        TelegramError.INVALID_ACCOUNT -> Res.string.telegram_error_account
        TelegramError.WRONG_MASTER_PASSWORD -> Res.string.telegram_error_master
        TelegramError.TELEGRAM_UNSUPPORTED -> Res.string.telegram_unsupported
        TelegramError.TELEGRAM_NOT_CONFIGURED -> Res.string.telegram_error_not_configured
        TelegramError.INVALID_API -> Res.string.telegram_error_api
        TelegramError.INVALID_CODE -> Res.string.telegram_error_code
        TelegramError.INVALID_PASSWORD -> Res.string.telegram_error_password
        TelegramError.TELEGRAM_FAILED -> Res.string.telegram_error_telegram
    }

internal val ExpiryKind.label: StringResource
    get() = when (this) {
        ExpiryKind.NUMBER_RENTAL -> Res.string.expiry_number
        ExpiryKind.CARD -> Res.string.expiry_card
        ExpiryKind.SERVER -> Res.string.expiry_server
        ExpiryKind.LICENSE -> Res.string.expiry_license
        ExpiryKind.DOCUMENT -> Res.string.expiry_document
    }

internal fun numberKindLabel(value: String): StringResource = when (value) {
    NumberKind.OWNED_SIM.name -> Res.string.number_kind_sim
    NumberKind.FRAGMENT.name -> Res.string.number_kind_fragment
    else -> Res.string.number_kind_rented
}

internal fun documentKindLabel(value: String): StringResource = when (value) {
    DocumentKind.PASSPORT.name -> Res.string.document_kind_passport
    DocumentKind.INTERNATIONAL_PASSPORT.name -> Res.string.document_kind_international_passport
    DocumentKind.DRIVER_LICENSE.name -> Res.string.document_kind_driver_license
    DocumentKind.ID_CARD.name -> Res.string.document_kind_id_card
    DocumentKind.VISA.name -> Res.string.document_kind_visa
    DocumentKind.RESIDENCE_PERMIT.name -> Res.string.document_kind_residence_permit
    DocumentKind.INSURANCE.name -> Res.string.document_kind_insurance
    else -> Res.string.document_kind_other
}
