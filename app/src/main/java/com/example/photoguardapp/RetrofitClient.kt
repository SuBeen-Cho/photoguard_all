package com.example.photoguardapp

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Retrofit 클라이언트 설정
 */
object RetrofitClient {
    
    // 에뮬레이터용: http://10.0.2.2:8000
    // 실제 기기용: http://[PC_IP]:8000
    // 실제 기기에서 사용할 경우 이 값을 PC의 IP 주소로 변경하세요
    const val BASE_URL = "http://223.194.139.47:8000"
    
    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }
    
    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(60, TimeUnit.SECONDS)  // 연결 타임아웃: 60초
        .readTimeout(600, TimeUnit.SECONDS)     // 읽기 타임아웃: 600초 (10분, PhotoGuard 처리 시간 고려)
        .writeTimeout(60, TimeUnit.SECONDS)     // 쓰기 타임아웃: 60초
        .build()
    
    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    
    val apiService: ApiService = retrofit.create(ApiService::class.java)
    
    /**
     * 실제 기기에서 사용할 경우 PC IP 주소로 변경
     */
    fun updateBaseUrl(pcIpAddress: String) {
        // 필요시 동적으로 URL 변경하는 로직 추가 가능
    }
}

