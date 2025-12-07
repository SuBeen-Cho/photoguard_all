package com.example.photoguardapp

import com.google.gson.annotations.SerializedName

/**
 * 서버 응답 모델
 */
data class ProcessResponse(
    @SerializedName("request_id")
    val requestId: Int,
    
    @SerializedName("status")
    val status: String,
    
    @SerializedName("result_path")
    val resultPath: String?,
    
    @SerializedName("metadata")
    val metadata: Map<String, Any>? = null
)

/**
 * 에러 응답 모델
 */
data class ErrorResponse(
    @SerializedName("status")
    val status: String,
    
    @SerializedName("error")
    val error: String
)

