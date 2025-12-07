package com.example.photoguardapp

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var btnSelectPhoto: Button
    private lateinit var imagePreview: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var statusText: TextView

    private var selectedImageUri: Uri? = null
    private var originalImageUri: Uri? = null // 갤러리에 저장된 원본 이미지 URI
    private var tempCopyFile: File? = null // 임시 사본 파일

    // 사진 촬영/선택을 위한 ActivityResultLauncher
    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data: Intent? = result.data
            if (data != null) {
                val uri = data.data ?: selectedImageUri
                if (uri != null) {
                    selectedImageUri = uri
                    Log.d(TAG, "[PhotoGuard] 이미지 선택됨: $uri")
                    processSelectedImage(uri)
                }
            } else if (selectedImageUri != null) {
                // 카메라로 촬영한 경우
                Log.d(TAG, "[PhotoGuard] 카메라로 촬영된 이미지: $selectedImageUri")
                processSelectedImage(selectedImageUri!!)
            }
        }
    }

    // 카메라 촬영을 위한 ActivityResultLauncher
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && selectedImageUri != null) {
            Log.d(TAG, "[PhotoGuard] 카메라로 촬영된 이미지: $selectedImageUri")
            processSelectedImage(selectedImageUri!!)
        }
    }

    // 권한 요청을 위한 ActivityResultLauncher
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.all { it.value }
        if (allGranted) {
            showImageSelectionDialog()
        } else {
            updateStatus("✗ 카메라/갤러리 접근 권한 필요", isError = true)
            Toast.makeText(this, "권한이 필요합니다.", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val TAG = "PhotoGuard"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupClickListeners()
    }

    private fun initViews() {
        btnSelectPhoto = findViewById(R.id.btnSelectPhoto)
        imagePreview = findViewById(R.id.imagePreview)
        progressBar = findViewById(R.id.progressBar)
        statusText = findViewById(R.id.statusText)

        updateStatus("대기 중...")
    }

    private fun setupClickListeners() {
        btnSelectPhoto.setOnClickListener {
            if (checkPermissions()) {
                showImageSelectionDialog()
            } else {
                requestPermissions()
            }
        }
    }

    private fun checkPermissions(): Boolean {
        val permissionsToRequest = mutableListOf<String>()

        // Android 13+ (API 33+)에서는 READ_MEDIA_IMAGES 사용
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_IMAGES
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.READ_MEDIA_IMAGES)
            }
        } else {
            // Android 12 이하에서는 READ_EXTERNAL_STORAGE 사용
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        // CAMERA 권한 확인
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.CAMERA)
        }

        return permissionsToRequest.isEmpty()
    }

    private fun requestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_IMAGES
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.READ_MEDIA_IMAGES)
            }
        } else {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.CAMERA)
        }

        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    private fun showImageSelectionDialog() {
        val options = arrayOf("📷 카메라로 촬영", "🖼️ 갤러리에서 선택")
        AlertDialog.Builder(this)
            .setTitle("사진 선택")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openCamera()
                    1 -> openGallery()
                }
            }
            .show()
    }

    private fun openCamera() {
        try {
            val photoFile = File(getExternalFilesDir(null), "temp_photo_${System.currentTimeMillis()}.jpg")
            selectedImageUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                photoFile
            )
            cameraLauncher.launch(selectedImageUri)
        } catch (e: Exception) {
            Log.e(TAG, "[PhotoGuard] 카메라 오픈 실패", e)
            updateStatus("✗ 카메라 오픈 실패", isError = true)
        }
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        imagePickerLauncher.launch(intent)
    }

    /**
     * 선택된 이미지 처리 (자동 트리거)
     */
    private fun processSelectedImage(uri: Uri) {
        lifecycleScope.launch {
            try {
                // UI 업데이트: 이미지 미리보기
                withContext(Dispatchers.Main) {
                    Glide.with(this@MainActivity)
                        .load(uri)
                        .into(imagePreview)
                    btnSelectPhoto.isEnabled = false
                    updateStatus("⏳ 이미지 처리 준비 중...")
                }

                // 1단계: 원본 이미지를 갤러리에 저장
                val savedUri = saveImageToGallery(uri, isOriginal = true)
                if (savedUri == null) {
                    throw Exception("원본 이미지 갤러리 저장에 실패했습니다.")
                }
                originalImageUri = savedUri
                Log.d(TAG, "[PhotoGuard] 원본 갤러리 저장: $savedUri")

                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 사진 처리 중 (1/3)...")
                }

                // 2단계: 임시 사본 파일 생성
                val copyFile = createTempCopy(uri)
                if (copyFile == null) {
                    throw Exception("임시 파일 생성에 실패했습니다.")
                }
                tempCopyFile = copyFile
                Log.d(TAG, "[PhotoGuard] 사본 생성: ${copyFile.absolutePath}")

                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 사진 처리 중 (2/3)...")
                    progressBar.visibility = View.VISIBLE
                }

                // 3단계: 서버로 전송 및 처리
                if (copyFile == null) {
                    throw Exception("임시 파일 생성에 실패했습니다.")
                }
                val processedImagePath = sendToServer(copyFile)
                Log.d(TAG, "[PhotoGuard] 서버 응답: $processedImagePath")

                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 사진 처리 중 (3/3)...")
                }

                // 4단계: 처리된 이미지 다운로드 및 갤러리 저장
                val protectedImageUri = downloadAndSaveProtectedImage(processedImagePath)
                if (protectedImageUri == null) {
                    throw Exception("보호 이미지 저장에 실패했습니다.")
                }
                Log.d(TAG, "[PhotoGuard] 보호 이미지 갤러리 저장: $protectedImageUri")

                // 5단계: 원본 이미지 삭제
                deleteOriginalImage(savedUri)
                Log.d(TAG, "[PhotoGuard] 원본 이미지 삭제 완료")

                // 6단계: 임시 파일 정리
                cleanupTempFiles()

                // 7단계: UI 최종 업데이트
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    updateStatus("✓ 보호 완료! 갤러리에 저장됨")
                    btnSelectPhoto.isEnabled = true

                    // 보호된 이미지 미리보기
                    if (protectedImageUri != null) {
                        Glide.with(this@MainActivity)
                            .load(protectedImageUri)
                            .into(imagePreview)
                    }

                    Toast.makeText(
                        this@MainActivity,
                        "보호 처리가 완료되었습니다!",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                Log.d(TAG, "[PhotoGuard] 전체 프로세스 완료")

            } catch (e: Exception) {
                Log.e(TAG, "[PhotoGuard] 처리 중 오류 발생", e)
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    btnSelectPhoto.isEnabled = true
                    handleError(e)
                }
            }
        }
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
                Log.e(TAG, "[PhotoGuard] 비트맵 디코딩 실패")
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
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    contentResolver.update(it, contentValues, null, null)
                }

                Log.d(TAG, "[PhotoGuard] 갤러리 저장 성공: $it")
                return@withContext it
            }

            null
        } catch (e: Exception) {
            Log.e(TAG, "[PhotoGuard] 갤러리 저장 실패", e)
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

            Log.d(TAG, "[PhotoGuard] 임시 사본 생성 성공: ${tempFile.absolutePath}")
            return@withContext tempFile
        } catch (e: Exception) {
            Log.e(TAG, "[PhotoGuard] 임시 사본 생성 실패", e)
            null
        }
    }

    /**
     * 서버로 이미지 전송
     */
    private suspend fun sendToServer(file: File?): String = withContext(Dispatchers.IO) {
        if (file == null || !file.exists()) {
            throw Exception("임시 파일이 존재하지 않습니다.")
        }

        try {
            Log.d(TAG, "[PhotoGuard] 서버 전송 시작...")

            val requestFile = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
            val multipartBody = MultipartBody.Part.createFormData("file", file.name, requestFile)

            val response = RetrofitClient.apiService.processImage(
                file = multipartBody,
                requestType = "immunize",
                useRealApi = true  // PhotoGuard API 자동 사용
            )

            if (response.isSuccessful) {
                val processResponse = response.body()
                if (processResponse != null && processResponse.status == "success") {
                    val resultPath = processResponse.resultPath
                    if (resultPath != null) {
                        Log.d(TAG, "[PhotoGuard] 서버 응답 성공: $resultPath")
                        return@withContext resultPath
                    } else {
                        throw Exception("서버 응답에 result_path가 없습니다.")
                    }
                } else {
                    throw Exception("서버 처리 실패: ${processResponse?.status}")
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "[PhotoGuard] 서버 오류: $errorBody")
                throw HttpException(response)
            }
        } catch (e: HttpException) {
            Log.e(TAG, "[PhotoGuard] HTTP 오류", e)
            throw Exception("서버 통신 오류: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "[PhotoGuard] 서버 전송 실패", e)
            throw Exception("서버 전송 실패: ${e.message}")
        }
    }

    /**
     * 처리된 이미지 다운로드 및 갤러리 저장
     */
    private suspend fun downloadAndSaveProtectedImage(imagePath: String): Uri? = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "[PhotoGuard] 이미지 다운로드 시작: $imagePath")

            // 서버에서 이미지 다운로드
            // RetrofitClient의 BASE_URL 사용
            val imageUrl = when {
                imagePath.startsWith("http://") || imagePath.startsWith("https://") -> imagePath
                imagePath.startsWith("/") -> "${RetrofitClient.BASE_URL}$imagePath"
                else -> "${RetrofitClient.BASE_URL}/$imagePath"
            }

            val request = okhttp3.Request.Builder()
                .url(imageUrl)
                .build()

            // 타임아웃 설정이 포함된 OkHttpClient 사용
            // PhotoGuard 처리는 시간이 오래 걸릴 수 있으므로 타임아웃을 길게 설정
            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)  // 연결 타임아웃: 60초
                .readTimeout(600, java.util.concurrent.TimeUnit.SECONDS)     // 읽기 타임아웃: 600초 (10분)
                .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)     // 쓰기 타임아웃: 60초
                .build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                response.body?.close()
                throw Exception("이미지 다운로드 실패: ${response.code}")
            }

            val imageBytes = response.body?.use { it.bytes() }
            if (imageBytes == null || imageBytes.isEmpty()) {
                throw Exception("이미지 데이터가 비어있습니다.")
            }

            // 다운로드한 이미지를 임시 파일에 저장
            val tempFile = File(cacheDir, "protected_image_${System.currentTimeMillis()}.jpg")
            FileOutputStream(tempFile).use { it.write(imageBytes) }

            // 비트맵으로 변환하여 갤러리에 저장
            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            if (bitmap == null) {
                throw Exception("비트맵 디코딩 실패")
            }

            val contentValues = ContentValues().apply {
                put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    "PhotoGuard_보호됨_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.jpg"
                )
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PhotoGuard")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                } else {
                    // Android 9 이하에서는 WRITE_EXTERNAL_STORAGE 권한 필요
                    // 이미 권한 체크를 했으므로 여기서는 추가 처리 불필요
                }
            }

            val imageUri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            )

            imageUri?.let {
                contentResolver.openOutputStream(it)?.use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    contentResolver.update(it, contentValues, null, null)
                }

                // 임시 파일 삭제
                tempFile.delete()

                Log.d(TAG, "[PhotoGuard] 보호 이미지 갤러리 저장 성공: $it")
                return@withContext it
            }

            null
        } catch (e: Exception) {
            Log.e(TAG, "[PhotoGuard] 이미지 다운로드/저장 실패", e)
            throw Exception("보호 이미지 저장 실패: ${e.message}")
        }
    }

    /**
     * 원본 이미지 삭제
     */
    private suspend fun deleteOriginalImage(uri: Uri?) = withContext(Dispatchers.IO) {
        if (uri == null) {
            Log.w(TAG, "[PhotoGuard] 삭제할 원본 이미지 URI가 없습니다.")
            return@withContext
        }

        try {
            val deleted = contentResolver.delete(uri, null, null)
            if (deleted > 0) {
                Log.d(TAG, "[PhotoGuard] 원본 이미지 삭제 성공")
            } else {
                Log.w(TAG, "[PhotoGuard] 원본 이미지 삭제 실패 (삭제된 행 수: $deleted)")
            }
        } catch (e: Exception) {
            Log.e(TAG, "[PhotoGuard] 원본 이미지 삭제 중 오류", e)
            // 삭제 실패해도 앱 크래시 방지
        }
    }

    /**
     * 임시 파일 정리
     */
    private fun cleanupTempFiles() {
        try {
            tempCopyFile?.delete()
            Log.d(TAG, "[PhotoGuard] 임시 파일 정리 완료")
        } catch (e: Exception) {
            Log.e(TAG, "[PhotoGuard] 임시 파일 정리 실패", e)
        }
    }

    /**
     * 상태 메시지 업데이트
     */
    private fun updateStatus(message: String, isError: Boolean = false) {
        statusText.text = message
        statusText.setTextColor(
            ContextCompat.getColor(
                this,
                if (isError) android.R.color.holo_red_dark else android.R.color.black
            )
        )
    }

    /**
     * 에러 처리
     */
    private fun handleError(e: Exception) {
        val errorMessage = when (e) {
            is java.net.UnknownHostException,
            is java.net.ConnectException -> "✗ 네트워크 연결 오류\n서버에 연결할 수 없습니다."
            is HttpException -> "✗ 서버 처리 실패\n${e.message}"
            else -> "✗ 오류 발생\n${e.message}"
        }
        updateStatus(errorMessage, isError = true)
        Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
    }
}
