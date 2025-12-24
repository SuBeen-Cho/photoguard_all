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
    
    /**
     * Meitu 스타일 보정 + PhotoGuard 보호 요청
     * @param file 업로드할 이미지 파일
     * @param style Meitu 스타일 이름 (모네풍, 필름카메라, 눈내리는밤, 레트로 퓨쳐리즘)
     * @param protect PhotoGuard 보호 적용 여부 (기본값: true)
     * @param protectionBudget PhotoGuard 노이즈 레벨 (기본값: 0.07)
     * @return MeituProtectResponse
     */
    @Multipart
    @POST("/api/meitu-protect")
    suspend fun meituProtect(
        @Part file: MultipartBody.Part,
        @Query("style") style: String,
        @Query("protect") protect: Boolean,
        @Query("protection_budget") protectionBudget: Double = 0.07
    ): Response<MeituProtectResponse>
    
    /**
     * Meitu 보정 진행률 조회
     * @param requestId 요청 ID
     * @return ProgressResponse
     */
    @retrofit2.http.GET("/api/meitu-protect/progress/{request_id}")
    suspend fun getMeituProgress(
        @retrofit2.http.Path("request_id") requestId: Int
    ): Response<ProgressResponse>
    
    /**
     * 얼굴 감지 (미리보기용)
     * @param file 업로드할 이미지 파일
     * @return FaceDetectionResponse
     */
    @Multipart
    @POST("/api/detect-faces")
    suspend fun detectFaces(
        @Part file: MultipartBody.Part
    ): Response<FaceDetectionResponse>
}

