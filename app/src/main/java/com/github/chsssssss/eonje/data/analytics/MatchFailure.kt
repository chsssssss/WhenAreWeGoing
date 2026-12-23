package com.github.chsssssss.eonje.data.analytics

import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** 자동 매칭이 어느 단계([Events.Stage])에서 왜([Events.MatchError] 또는 [errorName]) 실패했는지. 이벤트에 그대로 남긴다. */
data class MatchFailure(val stage: String, val error: String)

/**
 * 예외를 이벤트에 남길 짧은 이름으로 바꾼다. 예외 메시지에는 URL이나 검색어가 섞일 수 있어서 절대 그대로 남기지 않는다.
 * 저장소가 IOException으로 감싸 넘기는 경우가 있어 원인까지 따라가며 가장 구체적인 이름을 고른다.
 */
fun errorName(error: Throwable): String {
    val chain = generateSequence(error) { it.cause }.take(MAX_CAUSE_DEPTH).toList()
    return chain.firstNotNullOfOrNull(::specificName)
        ?: if (chain.any { it is IOException }) "network" else "other"
}

private fun specificName(error: Throwable): String? = when (error) {
    is FirebaseFunctionsException -> "functions_${error.code.name.lowercase()}"
    is HttpException -> "http_${error.code()}"
    is QuotaExceededException -> "gemini_quota"
    is RequestTimeoutException -> "gemini_timeout"
    is InvalidAPIKeyException -> "gemini_api_key"
    is ServiceDisabledException -> "gemini_disabled"
    is PromptBlockedException, is ResponseStoppedException -> "gemini_blocked"
    is ServerException -> if (error.message.orEmpty().contains("App Check")) "gemini_app_check" else "gemini_server"
    is SerializationException -> "bad_response"
    is SocketTimeoutException -> "timeout"
    is UnknownHostException -> "offline"
    else -> null
}

private const val MAX_CAUSE_DEPTH = 10
