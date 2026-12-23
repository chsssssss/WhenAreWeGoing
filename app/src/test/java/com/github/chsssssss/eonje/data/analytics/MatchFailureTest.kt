package com.github.chsssssss.eonje.data.analytics

import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class MatchFailureTest {

    @Test
    fun `감싼 예외는 원인의 이름을 남긴다`() {
        assertEquals("timeout", errorName(IOException("감쌈", SocketTimeoutException())))
        assertEquals("bad_response", errorName(SerializationException("깨진 응답")))
        assertEquals("http_429", errorName(HttpException(Response.error<Unit>(429, "".toResponseBody()))))
    }

    @Test
    fun `모르는 예외는 메시지를 남기지 않는다`() {
        assertEquals("network", errorName(IOException("https://www.instagram.com/p/abc/")))
        assertEquals("other", errorName(IllegalStateException("소하염")))
    }
}
