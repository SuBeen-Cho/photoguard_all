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
 * Meitu 보정 응답 모델
 */
data class MeituProtectResponse(
    @SerializedName("request_id")
    val requestId: Int,
    
    @SerializedName("status")
    val status: String,
    
    @SerializedName("result_path")
    val resultPath: String?,
    
    @SerializedName("style")
    val style: String?,
    
    @SerializedName("protection_score")
    val protectionScore: String?,
    
    @SerializedName("processing_time")
    val processingTime: String?,
    
    @SerializedName("metadata")
    val metadata: Map<String, Any>? = null
)

/**
 * 진행률 응답 모델
 */
data class ProgressResponse(
    @SerializedName("request_id")
    val requestId: Int,
    
    @SerializedName("progress")
    val progress: Int,
    
    @SerializedName("stage")
    val stage: String,
    
    @SerializedName("message")
    val message: String?,
    
    @SerializedName("timestamp")
    val timestamp: String?
)

/**
 * 얼굴 감지 응답 모델
 */
data class FaceDetectionResponse(
    @SerializedName("num_faces")
    val numFaces: Int,
    
    @SerializedName("face_boxes")
    val faceBoxes: List<FaceBox>,
    
    @SerializedName("image_size")
    val imageSize: ImageSize
)

/**
 * 얼굴 바운딩 박스 모델
 */
data class FaceBox(
    @SerializedName("x")
    val x: Int,
    
    @SerializedName("y")
    val y: Int,
    
    @SerializedName("width")
    val width: Int,
    
    @SerializedName("height")
    val height: Int
)

/**
 * 이미지 크기 모델
 */
data class ImageSize(
    @SerializedName("width")
    val width: Int,
    
    @SerializedName("height")
    val height: Int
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

