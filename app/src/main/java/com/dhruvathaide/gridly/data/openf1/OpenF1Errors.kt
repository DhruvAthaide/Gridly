package com.dhruvathaide.gridly.data.openf1

import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class OpenF1HttpException(val url: String, val status: Int, val body: String, val retryAfterSeconds: Long?) :
    IOException("OpenF1 $url failed with HTTP $status: $body")

class OpenF1DecodeException(val source: String, cause: Throwable) :
    IOException("Data from $source could not be decoded: ${cause.message}", cause)

/** A short, actionable message for the screen. The exception itself keeps the technical detail. */
fun IOException.userMessage(): String = when (this) {
    is OpenF1HttpException -> when {
        status == 429 -> "Too many requests. Wait a minute and try again."
        status == 401 || status == 403 -> "The data provider is restricting access. This can happen during a live session."
        status >= 500 -> "The data provider is having problems (error $status)."
        else -> "The request failed (error $status)."
    }
    is OpenF1DecodeException ->
        "Received data the app couldn't read. On public Wi-Fi, check that you're signed in."
    is HttpRequestTimeoutException, is SocketTimeoutException -> "The connection timed out. Check your signal and retry."
    is UnknownHostException, is ConnectException -> "No internet connection."
    else -> "Network problem. Check your connection and retry."
}
