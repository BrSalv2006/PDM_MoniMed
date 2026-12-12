package pt.ubi.di.pdm.monimed.ui.viewmodel

import androidx.annotation.StringRes
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import pt.ubi.di.pdm.monimed.R
import pt.ubi.di.pdm.monimed.data.repository.AccountRoleMismatchException
import pt.ubi.di.pdm.monimed.data.repository.SessionMissingAfterSignInException
import pt.ubi.di.pdm.monimed.ui.state.UiText
import java.io.IOException

internal fun mapAuthFailureToUiText(
    error: Throwable,
    @StringRes fallbackRes: Int,
    isLinkingFlow: Boolean = false
): UiText = when (error) {
    is SessionMissingAfterSignInException ->
        UiText.StringResource(R.string.auth_error_session_not_found)
    is AccountRoleMismatchException -> UiText.StringResource(
        if (error.isAccountAutonomous) {
            R.string.auth_error_role_mismatch_autonomous
        } else {
            R.string.auth_error_role_mismatch_caregiver
        }
    )
    is AuthRestException -> mapAuthErrorSlug(error.errorCode, error.error, fallbackRes)
    is RestException -> {
        when {
            isLinkingFlow && (
                error.error == "P0429" ||
                    error.description?.contains("Demasiadas tentativas", ignoreCase = true) == true
                ) ->
                UiText.StringResource(R.string.auth_error_link_rate_limited)
            isLinkingFlow && error.statusCode in 400..499 ->
                UiText.StringResource(R.string.auth_error_invalid_pin)
            isLinkingFlow ->
                UiText.StringResource(R.string.auth_error_network_unavailable)
            else ->
                mapAuthErrorSlug(null, error.error, fallbackRes)
        }
    }
    is HttpRequestException, is IOException ->
        UiText.StringResource(R.string.auth_error_network_unavailable)
    else -> UiText.StringResource(fallbackRes)
}

internal fun mapAuthErrorSlug(
    errorCode: AuthErrorCode?,
    rawSlug: String?,
    @StringRes fallbackRes: Int
): UiText {
    val slug = errorCode?.value ?: rawSlug?.trim()?.lowercase()
    val resId = when (slug) {
        AuthErrorCode.SmsSendFailed.value,
        AuthErrorCode.PhoneProviderDisabled.value,
        AuthErrorCode.ProviderDisabled.value,
        AuthErrorCode.HookTimeout.value,
        AuthErrorCode.HookTimeoutAfterRetry.value,
        AuthErrorCode.HookPayloadOverSizeLimit.value,
        AuthErrorCode.HookPayloadInvalidContentType.value ->
            R.string.auth_error_sms_service_unavailable
        AuthErrorCode.UserNotFound.value,
        AuthErrorCode.OtpDisabled.value,
        AuthErrorCode.SignupDisabled.value ->
            R.string.auth_error_phone_not_registered
        AuthErrorCode.PhoneExists.value,
        AuthErrorCode.UserAlreadyExists.value ->
            R.string.auth_error_phone_already_registered
        AuthErrorCode.OtpExpired.value,
        AuthErrorCode.InvalidCredentials.value,
        AuthErrorCode.ValidationFailed.value,
        AuthErrorCode.BadJwt.value,
        AuthErrorCode.PhoneNotConfirmed.value ->
            R.string.auth_error_invalid_otp_or_network
        AuthErrorCode.OverSmsSendRateLimit.value,
        AuthErrorCode.OverRequestRateLimit.value ->
            R.string.auth_error_rate_limited
        AuthErrorCode.RequestTimeout.value ->
            R.string.auth_error_network_unavailable
        else -> fallbackRes
    }
    return UiText.StringResource(resId)
}
