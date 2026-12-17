package com.stormmega.emulator.data

import com.stormmega.emulator.BuildConfig
import com.stormmega.emulator.sgw.SgwSmartDns
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttpClient instances with dynamic STORM MEGA version User-Agent and SgwSmartDns.
 */
object StormHttpClient {
    val userAgent: String = "STORM-MEGA/${BuildConfig.VERSION_NAME} (Android)"

    private val sharedPool = ConnectionPool(8, 2, TimeUnit.MINUTES)

    val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(SgwSmartDns)
            .connectionPool(sharedPool)
            .protocols(listOf(Protocol.HTTP_1_1))
            .retryOnConnectionFailure(true)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val mediaClient: OkHttpClient by lazy {
        apiClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .build()
    }

    val downloadClient: OkHttpClient by lazy {
        apiClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .build()
    }
}
