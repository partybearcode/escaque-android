package com.escaque.app.ui.common

import android.content.Context
import com.escaque.api.ApiError
import com.escaque.app.R

/** Mensaje para el usuario según el error de la API. */
fun ApiError.message(context: Context): String = when (this) {
    ApiError.Network -> context.getString(R.string.error_network)
    ApiError.Unauthorized -> context.getString(R.string.error_session)
    ApiError.Forbidden -> context.getString(R.string.error_forbidden)
    ApiError.NotFound -> context.getString(R.string.error_not_found)
    is ApiError.Conflict -> message ?: context.getString(R.string.error_conflict)
    is ApiError.Validation -> fields.values.firstOrNull() ?: message ?: context.getString(R.string.error_validation)
    is ApiError.Server -> context.getString(R.string.error_server, code)
}
