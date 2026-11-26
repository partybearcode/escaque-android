package com.escaque.api

import com.escaque.api.dto.ProblemDto
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

sealed interface ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>
    data class Fail(val error: ApiError) : ApiResult<Nothing>
}

sealed interface ApiError {
    data object Network : ApiError
    data object Unauthorized : ApiError
    data object Forbidden : ApiError
    data object NotFound : ApiError
    data class Conflict(val message: String?) : ApiError
    data class Validation(val message: String?, val fields: Map<String, String>) : ApiError
    data class Server(val code: Int, val message: String?) : ApiError
}

/** Transforma el valor si la llamada ha ido bien. */
inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Ok -> ApiResult.Ok(transform(value))
    is ApiResult.Fail -> this
}

/** Devuelve el valor o null si ha fallado. */
fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Ok)?.value

/** Ejecuta una llamada y convierte las excepciones de red y HTTP en un ApiError. */
suspend fun <T> apiCall(block: suspend () -> T): ApiResult<T> = try {
    ApiResult.Ok(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    ApiResult.Fail(errorFromHttp(e.code(), e.response()?.errorBody()?.string()))
} catch (e: IOException) {
    ApiResult.Fail(ApiError.Network)
} catch (e: SerializationException) {
    ApiResult.Fail(ApiError.Server(0, e.message))
}

/** Ejecuta una llamada que responde sin cuerpo (204). */
suspend fun apiCallNoBody(block: suspend () -> Response<Unit>): ApiResult<Unit> = when (val r = apiCall(block)) {
    is ApiResult.Fail -> r
    is ApiResult.Ok -> if (r.value.isSuccessful) ApiResult.Ok(Unit)
    else ApiResult.Fail(errorFromHttp(r.value.code(), r.value.errorBody()?.string()))
}

/** Convierte un código HTTP y su cuerpo Problem Details en un ApiError. */
fun errorFromHttp(code: Int, body: String?): ApiError {
    val problem = body?.takeIf { it.isNotBlank() }?.let {
        runCatching { ApiClient.json.decodeFromString(ProblemDto.serializer(), it) }.getOrNull()
    }
    val message = problem?.detail ?: problem?.title
    return when (code) {
        400, 422 -> ApiError.Validation(message, problem?.errores.orEmpty())
        401 -> ApiError.Unauthorized
        403 -> ApiError.Forbidden
        404 -> ApiError.NotFound
        409 -> ApiError.Conflict(message)
        else -> ApiError.Server(code, message)
    }
}
