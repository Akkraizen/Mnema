package dev.akkraizen.mnema.ui.components

import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.RecoveryHintKind
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.presentation.editor.EditorError
import dev.akkraizen.mnema.presentation.editor.EditorField
import dev.akkraizen.mnema.presentation.items.FieldKey
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource

internal val ItemType.label: StringResource
    get() = when (this) {
        ItemType.LOGIN -> Res.string.type_login
        ItemType.CARD -> Res.string.type_card
        ItemType.NOTE -> Res.string.type_note
        ItemType.IDENTITY -> Res.string.type_identity
        ItemType.DOCUMENT -> Res.string.type_document
        ItemType.PHONE -> Res.string.type_phone
        ItemType.EMAIL -> Res.string.type_email
        ItemType.RECOVERY_CODES -> Res.string.type_recovery_codes
        ItemType.SERVER -> Res.string.type_server
        ItemType.LICENSE -> Res.string.type_license
    }

internal val FieldKey.label: StringResource
    get() = when (this) {
        FieldKey.USERNAME -> Res.string.field_username
        FieldKey.PASSWORD -> Res.string.field_password
        FieldKey.URL -> Res.string.field_url
        FieldKey.NOTES -> Res.string.field_notes
        FieldKey.CARDHOLDER -> Res.string.field_cardholder
        FieldKey.CARD_NUMBER -> Res.string.field_card_number
        FieldKey.EXPIRY -> Res.string.field_expiry
        FieldKey.SECURITY_CODE -> Res.string.field_security_code
        FieldKey.TEXT -> Res.string.field_text
        FieldKey.FULL_NAME -> Res.string.field_full_name
        FieldKey.EMAIL -> Res.string.field_email
        FieldKey.PHONE -> Res.string.field_phone
        FieldKey.ADDRESS -> Res.string.field_address
        FieldKey.NUMBER -> Res.string.field_number
        FieldKey.PROVIDER -> Res.string.field_provider
        FieldKey.PROVIDER_URL -> Res.string.field_provider_url
        FieldKey.EXPIRES_ON -> Res.string.field_expires_on
        FieldKey.EMAIL_ADDRESS -> Res.string.field_email_address
        FieldKey.RECOVERY_CODE -> Res.string.field_recovery_code
        FieldKey.HOST -> Res.string.field_host
        FieldKey.PORT -> Res.string.field_port
        FieldKey.PRIVATE_KEY -> Res.string.field_private_key
        FieldKey.PASSPHRASE -> Res.string.field_passphrase
        FieldKey.PRODUCT -> Res.string.field_product
        FieldKey.LICENSEE -> Res.string.field_licensee
        FieldKey.LICENSE_KEY -> Res.string.field_license_key
        FieldKey.SELLER -> Res.string.field_seller
        FieldKey.TERM -> Res.string.field_term
        FieldKey.EXPIRES_YEARLY -> Res.string.field_expires_yearly
        FieldKey.EXPIRES_MONTHLY -> Res.string.field_expires_monthly
        FieldKey.SECURITY_QUESTION -> Res.string.recovery_security_question
        FieldKey.TRUSTED_CONTACT -> Res.string.recovery_trusted_contact
        FieldKey.RECOVERY_OTHER -> Res.string.recovery_other
        FieldKey.NUMBER_KIND -> Res.string.field_number_kind
        FieldKey.NUMBER_STATUS -> Res.string.field_number_status
        FieldKey.PREVIOUS_PASSWORD -> Res.string.field_previous_password
        FieldKey.DOCUMENT_KIND -> Res.string.field_document_kind
        FieldKey.DOCUMENT_NUMBER -> Res.string.field_document_number
        FieldKey.ISSUER -> Res.string.field_issuer
        FieldKey.ISSUED_ON -> Res.string.field_issued_on
        FieldKey.PRICE -> Res.string.field_price
        FieldKey.ROTATION_DAYS -> Res.string.field_rotation_days
        FieldKey.LAST_USED -> Res.string.field_last_used
    }

internal val EditorField.label: StringResource
    get() = when (this) {
        EditorField.TITLE -> Res.string.field_title
        EditorField.DOCUMENT_KIND -> Res.string.field_document_kind
        EditorField.DOCUMENT_NUMBER -> Res.string.field_document_number
        EditorField.ISSUER -> Res.string.field_issuer
        EditorField.ISSUED_ON -> Res.string.field_issued_on_input
        EditorField.HOST -> Res.string.field_host
        EditorField.PORT -> Res.string.field_port
        EditorField.PRODUCT -> Res.string.field_product
        EditorField.LICENSEE -> Res.string.field_licensee
        EditorField.PRIVATE_KEY -> Res.string.field_private_key
        EditorField.PASSPHRASE -> Res.string.field_passphrase
        EditorField.LICENSE_KEY -> Res.string.field_license_key
        EditorField.SELLER -> Res.string.field_seller
        EditorField.USERNAME -> Res.string.field_username
        EditorField.PASSWORD -> Res.string.field_password
        EditorField.URLS -> Res.string.field_urls
        EditorField.WEBSITE -> Res.string.field_url
        EditorField.TOTP_SECRET -> Res.string.field_totp_secret
        EditorField.CARDHOLDER -> Res.string.field_cardholder
        EditorField.CARD_NUMBER -> Res.string.field_card_number
        EditorField.CARD_EXPIRY -> Res.string.field_card_expiry
        EditorField.RENEWAL_DAYS -> Res.string.field_renewal_days
        EditorField.NO_EXPIRY -> Res.string.field_no_expiry
        EditorField.SECURITY_CODE -> Res.string.field_security_code
        EditorField.TEXT -> Res.string.field_text
        EditorField.FULL_NAME -> Res.string.field_full_name
        EditorField.EMAIL -> Res.string.field_email
        EditorField.PHONE -> Res.string.field_phone
        EditorField.ADDRESS -> Res.string.field_address
        EditorField.NUMBER -> Res.string.field_number
        EditorField.PROVIDER -> Res.string.field_provider
        EditorField.PROVIDER_URL -> Res.string.field_provider_url
        EditorField.EXPIRES_ON -> Res.string.field_expires_on_input
        EditorField.NUMBER_KIND -> Res.string.field_number_kind
        EditorField.EMAIL_ADDRESS -> Res.string.field_email_address
        EditorField.CODES -> Res.string.field_codes
        EditorField.TAGS -> Res.string.tags_field
        EditorField.STATUS -> Res.string.field_status
        EditorField.NOTES -> Res.string.field_notes
        EditorField.ROTATION_DAYS -> Res.string.field_rotation_days
        EditorField.PRICE -> Res.string.field_price_input
        EditorField.CURRENCY -> Res.string.field_currency
        EditorField.LAST_USED -> Res.string.field_last_used
    }

internal val ItemStatus.label: StringResource
    get() = when (this) {
        ItemStatus.ACTIVE -> Res.string.item_status_active
        ItemStatus.ARCHIVED -> Res.string.item_status_archived
        ItemStatus.CLOSED -> Res.string.item_status_closed
    }

internal val TwoFactorMethod.label: StringResource
    get() = when (this) {
        TwoFactorMethod.AUTHENTICATOR -> Res.string.two_factor_authenticator
        TwoFactorMethod.SMS -> Res.string.two_factor_sms
        TwoFactorMethod.EMAIL_CODE -> Res.string.two_factor_email_code
        TwoFactorMethod.PHONE_CALL -> Res.string.two_factor_phone_call
        TwoFactorMethod.SECURITY_KEY -> Res.string.two_factor_security_key
        TwoFactorMethod.PASSKEY -> Res.string.two_factor_passkey
        TwoFactorMethod.APP_PROMPT -> Res.string.two_factor_app_prompt
        TwoFactorMethod.BACKUP_CODES -> Res.string.two_factor_backup_codes
    }

internal val RecoveryHintKind.label: StringResource
    get() = when (this) {
        RecoveryHintKind.SECURITY_QUESTION -> Res.string.recovery_security_question
        RecoveryHintKind.TRUSTED_CONTACT -> Res.string.recovery_trusted_contact
        RecoveryHintKind.OTHER -> Res.string.recovery_other
    }

internal val EditorError.message: StringResource
    get() = when (this) {
        EditorError.TITLE_REQUIRED -> Res.string.error_title_required
        EditorError.VALUE_REQUIRED -> Res.string.error_value_required
        EditorError.INVALID_EXPIRY -> Res.string.error_invalid_expiry
        EditorError.INVALID_RENEWAL -> Res.string.error_invalid_renewal
        EditorError.INVALID_DATE -> Res.string.error_invalid_date
        EditorError.EXPIRES_BEFORE_ISSUE -> Res.string.error_expires_before_issue
        EditorError.INVALID_PORT -> Res.string.error_invalid_port
        EditorError.INVALID_TOTP_SECRET -> Res.string.error_invalid_totp_secret
        EditorError.SAVE_FAILED -> Res.string.error_save_failed
        EditorError.INVALID_ROTATION -> Res.string.error_invalid_rotation
        EditorError.INVALID_PRICE -> Res.string.error_invalid_price
        EditorError.INVALID_CURRENCY -> Res.string.error_invalid_currency
    }
