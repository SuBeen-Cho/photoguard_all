package com.example.photoguardapp

import android.app.Notification
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 백그라운드 이미지 처리 서비스
 * Foreground Service로 실행되어 앱을 닫아도 처리 계속
 */
class ImageProcessingService : Service() {
    
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val TAG = "ImageProcessingService"
    
    companion object {
        const val ACTION_START_PROCESSING = "com.example.photoguardapp.START_PROCESSING"
        const val ACTION_START_MEITU = "com.example.photoguardapp.START_MEITU"
        const val EXTRA_IMAGE_URI = "image_uri"
        const val EXTRA_ORIGINAL_URI = "original_uri"
        const val EXTRA_MEITU_STYLE = "meitu_style"
        const val EXTRA_MEITU_PROTECT = "meitu_protect"
        const val EXTRA_PROTECTION_BUDGET = "protection_budget"
        
        private const val NOTIFICATION_ID = 1001
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "서비스 생성")
        NotificationHelper.createNotificationChannel(this)
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "서비스 시작: ${intent?.action}")
        
        when (intent?.action) {
            ACTION_START_PROCESSING -> {
                val imageUri = intent.getStringExtra(EXTRA_IMAGE_URI)
                if (imageUri != null) {
                    startForegroundService()
                    processImage(Uri.parse(imageUri))
                } else {
                    stopSelf()
                }
            }
            ACTION_START_MEITU -> {
                val imageUri = intent.getStringExtra(EXTRA_IMAGE_URI)
                val style = intent.getStringExtra(EXTRA_MEITU_STYLE) ?: "눈내리는밤"
                val protect = intent.getBooleanExtra(EXTRA_MEITU_PROTECT, true)
                val protectionBudget = intent.getDoubleExtra(EXTRA_PROTECTION_BUDGET, 0.07)
                
                if (imageUri != null) {
                    startForegroundService()
                    processMeituImage(Uri.parse(imageUri), style, protect, protectionBudget)
                } else {
                    stopSelf()
                }
            }
            else -> {
                stopSelf()
            }
        }
        
        return START_NOT_STICKY
    }
    
    override fun onBind(intent: Intent?): IBinder? = null
    
    /**
     * Foreground Service 시작
     */
    private fun startForegroundService() {
        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_ID)
            .setContentTitle("PhotoGuard 처리 중...")
            .setContentText("이미지 처리가 진행 중입니다")
            .setSmallIcon(android.R.drawable.ic_menu_upload)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ (API 34+)
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }
    
    /**
     * 기본 PhotoGuard 이미지 처리
     */
    private fun processImage(imageUri: Uri) {
        Log.d(TAG, "=".repeat(80))
        Log.d(TAG, "[Service] PhotoGuard 이미지 처리 시작")
        Log.d(TAG, "[Service] 이미지 URI: $imageUri")
        Log.d(TAG, "=".repeat(80))
        
        serviceScope.launch {
            try {
                updateNotification(5, "이미지 준비 중...")
                Log.d(TAG, "[Service] 1단계: 이미지 준비 시작")
                
                // 1단계: 원본 이미지를 갤러리에 저장
                val savedUri = saveImageToGallery(imageUri, isOriginal = true)
                if (savedUri == null) {
                    throw Exception("원본 이미지 갤러리 저장에 실패했습니다.")
                }
                Log.d(TAG, "[Service] 원본 갤러리 저장 완료: $savedUri")
                
                updateNotification(10, "임시 파일 생성 중...")
                Log.d(TAG, "[Service] 2단계: 임시 파일 생성 시작")
                
                // 2단계: 임시 사본 파일 생성
                val copyFile = createTempCopy(imageUri)
                if (copyFile == null) {
                    throw Exception("임시 파일 생성에 실패했습니다.")
                }
                Log.d(TAG, "[Service] 사본 생성 완료: ${copyFile.absolutePath}, 크기: ${copyFile.length()} bytes")
                
                updateNotification(20, "서버로 전송 중...")
                Log.d(TAG, "[Service] 3단계: 서버로 전송 시작")
                
                // 3단계: 서버로 전송 및 처리
                val processedImagePath = sendToServer(copyFile)
                Log.d(TAG, "[Service] 서버 응답 수신: $processedImagePath")
                
                updateNotification(70, "처리된 이미지 다운로드 중...")
                
                // 4단계: 처리된 이미지 다운로드 및 갤러리 저장
                val protectedImageUri = downloadAndSaveProtectedImage(processedImagePath)
                if (protectedImageUri == null) {
                    throw Exception("보호 이미지 저장에 실패했습니다.")
                }
                Log.d(TAG, "보호 이미지 갤러리 저장: $protectedImageUri")
                
                updateNotification(90, "정리 중...")
                
                // 5단계: 원본 이미지 삭제
                deleteOriginalImage(savedUri)
                Log.d(TAG, "원본 이미지 삭제 완료")
                
                // 6단계: 임시 파일 정리
                cleanupTempFiles(copyFile)
                
                updateNotification(100, "완료!")
                
                // 완료 알림 표시
                NotificationHelper.showCompleteNotification(
                    this@ImageProcessingService,
                    protectedImageUri.toString(),
                    isMeitu = false
                )
                
                Log.d(TAG, "전체 프로세스 완료")
                stopSelf()
                
            } catch (e: Exception) {
                Log.e(TAG, "처리 중 오류 발생", e)
                NotificationHelper.showErrorNotification(
                    this@ImageProcessingService,
                    "처리 실패: ${e.message}"
                )
                stopSelf()
            }
        }
    }
    
    /**
     * Meitu 보정 이미지 처리
     */
    private fun processMeituImage(
        imageUri: Uri,
        style: String,
        protect: Boolean,
        protectionBudget: Double
    ) {
        Log.d(TAG, "=".repeat(80))
        Log.d(TAG, "[Service] Meitu 이미지 처리 시작")
        Log.d(TAG, "[Service] 이미지 URI: $imageUri")
        Log.d(TAG, "[Service] 스타일: $style, 보호: $protect, 보호 강도: $protectionBudget")
        Log.d(TAG, "=".repeat(80))
        
        serviceScope.launch {
            try {
                updateNotification(5, "이미지 준비 중...")
                Log.d(TAG, "[Service] 1단계: 이미지 준비 시작")
                
                // 1단계: 임시 사본 파일 생성
                val copyFile = createTempCopy(imageUri)
                if (copyFile == null) {
                    throw Exception("임시 파일 생성에 실패했습니다.")
                }
                Log.d(TAG, "[Service] 사본 생성 완료: ${copyFile.absolutePath}, 크기: ${copyFile.length()} bytes")
                
                updateNotification(10, "서버로 전송 중...")
                Log.d(TAG, "[Service] 2단계: 서버로 전송 시작")
                
                // 2단계: 서버로 전송 및 request_id, result_path 받기
                val (requestId, resultPath) = sendToMeituServer(copyFile, style, protect, protectionBudget)
                Log.d(TAG, "[Service] Meitu 요청 ID: $requestId, Result Path: $resultPath")
                
                // 3단계: 진행률 폴링
                var progress = 10
                var lastProgress = 0
                var stage = "처리 시작"
                var finalResultPath = resultPath
                
                while (progress < 100) {
                    delay(500) // 0.5초마다 폴링
                    
                    if (!isActive) {
                        Log.d(TAG, "서비스가 중단되었습니다")
                        return@launch
                    }
                    
                    try {
                        val progressResponse = RetrofitClient.apiService.getMeituProgress(requestId)
                        if (progressResponse.isSuccessful) {
                            val progressData = progressResponse.body()
                            if (progressData != null) {
                                progress = progressData.progress
                                stage = progressData.stage
                                val message = progressData.message ?: ""
                                
                                // 진행률이 업데이트된 경우에만 알림 업데이트
                                if (progress != lastProgress) {
                                    updateNotification(progress, "$stage - $message")
                                    lastProgress = progress
                                }
                                
                                if (progress >= 100) {
                                    break
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "진행률 조회 실패: ${e.message}")
                        // 진행률 조회 실패해도 계속 시도
                    }
                }
                
                updateNotification(95, "처리된 이미지 다운로드 중...")
                
                // 4단계: 처리된 이미지 다운로드
                val enhancedImageUri = downloadAndSaveEnhancedImage(finalResultPath, style)
                if (enhancedImageUri == null) {
                    throw Exception("보정 이미지 저장에 실패했습니다.")
                }
                Log.d(TAG, "보정 이미지 갤러리 저장: $enhancedImageUri")
                
                updateNotification(100, "완료!")
                
                // 완료 알림 표시
                NotificationHelper.showCompleteNotification(
                    this@ImageProcessingService,
                    enhancedImageUri.toString(),
                    isMeitu = true
                )
                
                Log.d(TAG, "Meitu 처리 완료")
                stopSelf()
                
            } catch (e: Exception) {
                Log.e(TAG, "Meitu 처리 중 오류 발생", e)
                NotificationHelper.showErrorNotification(
                    this@ImageProcessingService,
                    "처리 실패: ${e.message}"
                )
                stopSelf()
            }
        }
    }
    
    /**
     * 알림 업데이트
     */
    private fun updateNotification(progress: Int, message: String) {
        NotificationHelper.showProcessingNotification(this, progress, message)
        
        // Foreground Service 알림도 업데이트
        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_ID)
            .setContentTitle("PhotoGuard 처리 중...")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_menu_upload)
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }
    
    /**
     * 이미지를 갤러리에 저장
     */
    private suspend fun saveImageToGallery(uri: Uri, isOriginal: Boolean): Uri? = withContext(Dispatchers.IO) {
        try {
            val bitmap = contentResolver.openInputStream(uri)?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream)
            }
            
            if (bitmap == null) {
                Log.e(TAG, "비트맵 디코딩 실패")
                return@withContext null
            }
            
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, if (isOriginal) {
                    SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date()) + ".jpg"
                } else {
                    "PhotoGuard_보호됨_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.jpg"
                })
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PhotoGuard")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            
            val imageUri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
            
            imageUri?.let {
                contentResolver.openOutputStream(it)?.use { outputStream ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, outputStream)
                }
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    contentResolver.update(it, contentValues, null, null)
                }
                
                return@withContext it
            }
            
            null
        } catch (e: Exception) {
            Log.e(TAG, "갤러리 저장 실패", e)
            null
        }
    }
    
    /**
     * 임시 사본 파일 생성
     */
    private suspend fun createTempCopy(uri: Uri): File? = withContext(Dispatchers.IO) {
        try {
            val cacheDir = cacheDir
            val tempFile = File(cacheDir, "temp_image_${System.currentTimeMillis()}.jpg")
            
            val inputStream: InputStream? = contentResolver.openInputStream(uri)
            val outputStream = FileOutputStream(tempFile)
            
            inputStream?.copyTo(outputStream)
            inputStream?.close()
            outputStream.close()
            
            return@withContext tempFile
        } catch (e: Exception) {
            Log.e(TAG, "임시 사본 생성 실패", e)
            null
        }
    }
    
    /**
     * 서버로 이미지 전송 (기본 보호)
     */
    private suspend fun sendToServer(file: File): String = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "[Server] 서버로 이미지 전송 시작: ${file.name}, 크기: ${file.length()} bytes")
            
            val requestFile = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
            val body = MultipartBody.Part.createFormData("file", file.name, requestFile)
            
            Log.d(TAG, "[Server] Retrofit API 호출 시작...")
            val response = RetrofitClient.apiService.processImage(body)
            Log.d(TAG, "[Server] Retrofit API 응답 수신: 성공=${response.isSuccessful}, 코드=${response.code()}")
            
            if (response.isSuccessful) {
                val result = response.body()
                Log.d(TAG, "[Server] 응답 본문: $result")
                if (result != null && result.resultPath != null) {
                    Log.d(TAG, "[Server] 서버 응답 성공: result_path=${result.resultPath}")
                    return@withContext result.resultPath!!
                } else {
                    Log.e(TAG, "[Server] 서버 응답에 result_path가 없습니다. result=$result")
                    throw Exception("서버 응답에 result_path가 없습니다.")
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "[Server] 서버 오류: 코드=${response.code()}, 본문=$errorBody")
                throw Exception("서버 오류: ${response.code()}")
            }
        } catch (e: HttpException) {
            Log.e(TAG, "[Server] HTTP 오류", e)
            throw Exception("서버 연결 실패: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "[Server] 서버 전송 실패", e)
            throw e
        }
    }
    
    /**
     * 서버로 Meitu 이미지 전송
     */
    private suspend fun sendToMeituServer(
        file: File,
        style: String,
        protect: Boolean,
        protectionBudget: Double
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "[Server] Meitu 서버로 이미지 전송 시작: ${file.name}, 크기: ${file.length()} bytes")
            Log.d(TAG, "[Server] 파라미터: style=$style, protect=$protect, protectionBudget=$protectionBudget")
            
            val requestFile = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
            val body = MultipartBody.Part.createFormData("file", file.name, requestFile)
            
            Log.d(TAG, "[Server] Meitu Retrofit API 호출 시작...")
            val response = RetrofitClient.apiService.meituProtect(
                body,
                style,
                protect,
                protectionBudget
            )
            Log.d(TAG, "[Server] Meitu Retrofit API 응답 수신: 성공=${response.isSuccessful}, 코드=${response.code()}")
            
            if (response.isSuccessful) {
                val result = response.body()
                Log.d(TAG, "[Server] Meitu 응답 본문: $result")
                if (result != null && result.resultPath != null) {
                    Log.d(TAG, "[Server] Meitu 서버 응답 성공: request_id=${result.requestId}, result_path=${result.resultPath}")
                    return@withContext Pair(result.requestId, result.resultPath!!)
                } else {
                    Log.e(TAG, "[Server] Meitu 서버 응답에 request_id 또는 result_path가 없습니다. result=$result")
                    throw Exception("서버 응답에 request_id 또는 result_path가 없습니다.")
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "[Server] Meitu 서버 오류: 코드=${response.code()}, 본문=$errorBody")
                throw Exception("서버 오류: ${response.code()}")
            }
        } catch (e: HttpException) {
            Log.e(TAG, "[Server] Meitu HTTP 오류", e)
            throw Exception("서버 연결 실패: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "[Server] Meitu 서버 전송 실패", e)
            throw e
        }
    }
    
    /**
     * 처리된 이미지 다운로드 및 저장 (기본 보호)
     */
    private suspend fun downloadAndSaveProtectedImage(imagePath: String): Uri? = withContext(Dispatchers.IO) {
        try {
            val imageUrl = if (imagePath.startsWith("http")) {
                imagePath
            } else {
                RetrofitClient.BASE_URL + imagePath
            }
            
            val client = OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(600, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
            
            val request = Request.Builder()
                .url(imageUrl)
                .build()
            
            val response = client.newCall(request).execute()
            
            if (!response.isSuccessful) {
                throw Exception("이미지 다운로드 실패: ${response.code}")
            }
            
            val bitmap = response.body?.byteStream()?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream)
            }
            
            if (bitmap == null) {
                throw Exception("비트맵 디코딩 실패")
            }
            
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "PhotoGuard_보호됨_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PhotoGuard")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            
            val imageUri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
            
            imageUri?.let {
                contentResolver.openOutputStream(it)?.use { outputStream ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, outputStream)
                }
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    contentResolver.update(it, contentValues, null, null)
                }
                
                return@withContext it
            }
            
            null
        } catch (e: Exception) {
            Log.e(TAG, "이미지 다운로드 및 저장 실패", e)
            null
        }
    }
    
    /**
     * 처리된 이미지 다운로드 및 저장 (Meitu 보정)
     */
    private suspend fun downloadAndSaveEnhancedImage(imagePath: String, style: String): Uri? = withContext(Dispatchers.IO) {
        try {
            // 실제로는 서버 응답에서 정확한 경로를 가져와야 함
            // 여기서는 간단히 처리
            val imageUrl = if (imagePath.startsWith("http")) {
                imagePath
            } else {
                RetrofitClient.BASE_URL + imagePath
            }
            
            val client = OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(1200, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
            
            val request = Request.Builder()
                .url(imageUrl)
                .build()
            
            val response = client.newCall(request).execute()
            
            if (!response.isSuccessful) {
                throw Exception("이미지 다운로드 실패: ${response.code}")
            }
            
            val bitmap = response.body?.byteStream()?.use { inputStream ->
                BitmapFactory.decodeStream(inputStream)
            }
            
            if (bitmap == null) {
                throw Exception("비트맵 디코딩 실패")
            }
            
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Meitu_${style}_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PhotoGuard")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            
            val imageUri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )
            
            imageUri?.let {
                contentResolver.openOutputStream(it)?.use { outputStream ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, outputStream)
                }
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    contentResolver.update(it, contentValues, null, null)
                }
                
                return@withContext it
            }
            
            null
        } catch (e: Exception) {
            Log.e(TAG, "이미지 다운로드 및 저장 실패", e)
            null
        }
    }
    
    /**
     * 원본 이미지 삭제
     */
    private suspend fun deleteOriginalImage(uri: Uri) = withContext(Dispatchers.IO) {
        try {
            contentResolver.delete(uri, null, null)
            Log.d(TAG, "원본 이미지 삭제 완료")
        } catch (e: Exception) {
            Log.w(TAG, "원본 이미지 삭제 실패", e)
        }
    }
    
    /**
     * 임시 파일 정리
     */
    private suspend fun cleanupTempFiles(file: File) = withContext(Dispatchers.IO) {
        try {
            if (file.exists()) {
                file.delete()
                Log.d(TAG, "임시 파일 삭제 완료")
            }
        } catch (e: Exception) {
            Log.w(TAG, "임시 파일 삭제 실패", e)
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        NotificationHelper.cancelProcessingNotification(this)
        Log.d(TAG, "서비스 종료")
    }
}

