package com.example.photoguardapp

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

/**
 * PhotoGuard API 서비스 인터페이스
 */
interface ApiService {
    
    /**
     * 이미지 처리 요청
     * @param file 업로드할 이미지 파일
     * @param requestType 요청 타입 ("immunize")
     * @param useRealApi 실제 PhotoGuard API 사용 여부 (기본값: true)
     * @return ProcessResponse
     */
    @Multipart
    @POST("/api/photoguard/process")
    suspend fun processImage(
        @Part file: MultipartBody.Part,
        @Query("request_type") requestType: String = "immunize",
        @Query("use_real_api") useRealApi: Boolean = true
    ): Response<ProcessResponse>
}

