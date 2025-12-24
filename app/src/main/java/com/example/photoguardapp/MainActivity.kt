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
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.widget.Spinner
import android.widget.CheckBox
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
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

    // 카메라 관련
    private lateinit var cameraExecutor: ExecutorService
    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null
    
    // UI 컴포넌트
    private lateinit var viewPager: androidx.viewpager2.widget.ViewPager2
    private lateinit var tabCamera: TextView
    private lateinit var tabEnhance: TextView
    private lateinit var tabIndicator: View
    private lateinit var tabCameraContainer: View
    private lateinit var tabEnhanceContainer: View
    
    // Fragment에서 사용할 수 있도록 nullable로 변경
    private var spinnerFilter: Spinner? = null
    private var checkboxProtect: CheckBox? = null
    
    private var selectedImageUri: Uri? = null
    private var originalImageUri: Uri? = null // 갤러리에 저장된 원본 이미지 URI
    private var tempCopyFile: File? = null // 임시 사본 파일
    private var isMeituMode: Boolean = false // Meitu 보정 모드 여부
    
    // 처리 중인 작업 추적
    private var currentProcessingJob: Job? = null
    private var isProcessingInForeground = false
    private var pendingProcessingData: PendingProcessingData? = null
    
    // 앱 생명주기 관찰자 (ProcessLifecycleOwner 사용)
    private val appLifecycleObserver = object : LifecycleObserver {
        @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
        fun onAppBackgrounded() {
            Log.d(TAG, "[Lifecycle] 앱이 백그라운드로 전환됨")
            // 포그라운드에서 처리 중이면 백그라운드 서비스로 전환
            if (isProcessingInForeground && currentProcessingJob != null && currentProcessingJob!!.isActive && pendingProcessingData != null) {
                Log.d(TAG, "[Lifecycle] 포그라운드 처리 중 -> 백그라운드 서비스로 전환")
                runOnUiThread {
                    switchToBackgroundService()
                }
            }
        }
        
        @OnLifecycleEvent(Lifecycle.Event.ON_START)
        fun onAppForegrounded() {
            Log.d(TAG, "[Lifecycle] 앱이 포그라운드로 전환됨")
        }
    }
    
    /**
     * 백그라운드 서비스로 전환하기 위한 데이터 클래스
     */
    private data class PendingProcessingData(
        val imageUri: Uri,
        val isMeitu: Boolean,
        val meituStyle: String? = null,
        val meituProtect: Boolean = false,
        val protectionBudget: Double = 0.07
    )
    
    // Meitu 스타일 목록
    private val meituStyles = listOf(
        "모네풍",
        "우주",
        "눈내리는밤",
        "레트로 퓨쳐리즘"
    )

    // 사진 촬영/선택을 위한 ActivityResultLauncher
    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data: Intent? = result.data
            if (data != null) {
                    val uri = data.data
                    if (uri != null) {
                        selectedImageUri = uri
                        Log.d(TAG, "[PhotoGuard] 이미지 선택됨: $uri, isMeituMode: $isMeituMode")
                        
                        if (isMeituMode) {
                        // Meitu 보정 모드: 필터 선택 UI 표시 (PhotoGuard 보호 적용 안 함)
                        Log.d(TAG, "[Meitu] Meitu 보정 모드 - 필터 선택 UI 표시")
                        showMeituFilterSelection(uri)
                    } else {
                        // 기본 보호 모드: PhotoGuard 보호 적용
                        Log.d(TAG, "[PhotoGuard] 기본 보호 모드 - PhotoGuard 보호 적용")
                        processSelectedImage(uri)
                    }
                } else {
                    // 이미지 선택 실패
                    Log.w(TAG, "[PhotoGuard] 이미지 URI가 null입니다.")
                    if (isMeituMode) {
                        isMeituMode = false  // Meitu 모드 해제
                        updateStatus("이미지 선택이 취소되었습니다.")
                    }
                }
            } else if (selectedImageUri != null) {
                // 카메라로 촬영한 경우
                Log.d(TAG, "[PhotoGuard] 카메라로 촬영된 이미지: $selectedImageUri, isMeituMode: $isMeituMode")
                if (isMeituMode) {
                    // Meitu 보정 모드: 필터 선택 UI 표시 (PhotoGuard 보호 적용 안 함)
                    Log.d(TAG, "[Meitu] Meitu 보정 모드 - 필터 선택 UI 표시")
                    showMeituFilterSelection(selectedImageUri!!)
                } else {
                    // 기본 보호 모드: PhotoGuard 보호 적용
                    Log.d(TAG, "[PhotoGuard] 기본 보호 모드 - PhotoGuard 보호 적용")
                    processSelectedImage(selectedImageUri!!)
                }
            } else {
                // 이미지 선택 실패
                Log.w(TAG, "[PhotoGuard] 이미지 선택이 취소되었습니다.")
                if (isMeituMode) {
                    isMeituMode = false  // Meitu 모드 해제
                    updateStatus("이미지 선택이 취소되었습니다.")
                }
            }
        } else {
            // 사용자가 갤러리에서 취소하거나 뒤로 가기를 누른 경우
            Log.d(TAG, "[PhotoGuard] 이미지 선택 취소됨")
            if (isMeituMode) {
                isMeituMode = false  // Meitu 모드 해제
                updateStatus("이미지 선택이 취소되었습니다.")
            }
        }
    }

    // 카메라 촬영을 위한 ActivityResultLauncher
    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && selectedImageUri != null) {
            Log.d(TAG, "[PhotoGuard] 카메라로 촬영된 이미지: $selectedImageUri, isMeituMode: $isMeituMode")
            if (isMeituMode) {
                // Meitu 보정 모드: 필터 선택 UI 표시 (PhotoGuard 보호 적용 안 함)
                Log.d(TAG, "[Meitu] Meitu 보정 모드 - 필터 선택 UI 표시")
                showMeituFilterSelection(selectedImageUri!!)
            } else {
                // 기본 보호 모드: PhotoGuard 보호 적용
                Log.d(TAG, "[PhotoGuard] 기본 보호 모드 - PhotoGuard 보호 적용")
                processSelectedImage(selectedImageUri!!)
            }
        }
    }

    // 권한 요청을 위한 ActivityResultLauncher
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.all { it.value }
        
        // 권한 상태 로깅
        permissions.forEach { (permission, granted) ->
            Log.d(TAG, "[Permission] $permission: ${if (granted) "허용됨" else "거부됨"}")
        }
        
        if (allGranted) {
            Log.d(TAG, "[Permission] 모든 권한이 허용되었습니다.")
            // Fragment에서 카메라를 시작하므로 여기서는 제거
            
            // Meitu 모드인지 확인하여 적절한 함수 호출
            if (isMeituMode) {
                Log.d(TAG, "[Meitu] 권한 허용됨 - Meitu 보정 모드로 갤러리 열기")
                openGalleryForMeitu()
            }
            // 기본 모드에서는 Fragment에서 카메라 미리보기 표시
        } else {
            Log.w(TAG, "[Permission] 일부 권한이 거부되었습니다.")
            
            // 거부된 권한 확인
            val deniedPermissions = permissions.filter { !it.value }.keys.toList()
            Log.w(TAG, "[Permission] 거부된 권한: $deniedPermissions")
            
            // 영구적으로 거부되었는지 확인
            val permanentlyDenied = deniedPermissions.any { permission ->
                !ActivityCompat.shouldShowRequestPermissionRationale(this, permission)
            }
            
            if (permanentlyDenied) {
                // 영구적으로 거부된 경우: 설정으로 이동 안내
                Log.w(TAG, "[Permission] 권한이 영구적으로 거부되었습니다. 설정으로 이동 안내.")
                showPermissionSettingsDialog()
            } else {
                // 일시적으로 거부된 경우: 다시 요청 가능
                updateStatus("✗ 카메라/갤러리 접근 권한 필요", isError = true)
                Toast.makeText(this, "권한이 필요합니다. 다시 시도해주세요.", Toast.LENGTH_LONG).show()
            }
            
            // 권한이 거부되면 Meitu 모드 해제
            if (isMeituMode) {
                isMeituMode = false
            }
        }
    }

    companion object {
        private const val TAG = "PhotoGuard"
    }

            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                
                // Material3 동적 색상 시스템 초기화
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    val dynamicColors = com.example.photoguardapp.utils.DynamicColorHelper.getNightSkyColorPalette(this)
                    // 동적 색상 적용 (필요시 추가 구현)
                }
                
                setContentView(R.layout.activity_main_new)

        initViews()
        setupClickListeners()
        setupViewPager()
    }

    private fun initViews() {
        // 카메라 관련
        cameraExecutor = Executors.newSingleThreadExecutor()
        
        // ViewPager 및 탭
        viewPager = findViewById(R.id.viewPager)
        tabCamera = findViewById(R.id.tabCamera)
        tabEnhance = findViewById(R.id.tabEnhance)
        tabIndicator = findViewById(R.id.tabIndicator)
        tabCameraContainer = findViewById(R.id.tabCameraContainer)
        tabEnhanceContainer = findViewById(R.id.tabEnhanceContainer)
        
        // 앱 생명주기 관찰자 등록
        ProcessLifecycleOwner.get().lifecycle.addObserver(appLifecycleObserver)
        
        // 카메라 초기화
        if (checkPermissions()) {
            // ViewPager 설정 후 카메라 시작
        } else {
            requestPermissions()
        }
    }
    
    private var cameraFragment: CameraFragment? = null
    private var enhanceFragment: EnhanceFragment? = null
    
    private fun setupViewPager() {
        cameraFragment = CameraFragment()
        enhanceFragment = EnhanceFragment()
        
        val fragments = listOf(
            cameraFragment!!,
            enhanceFragment!!
        )
        
        viewPager.adapter = MainPagerAdapter(this, fragments)
        viewPager.isUserInputEnabled = true
        
        // 탭 클릭 리스너
        tabCamera.setOnClickListener {
            viewPager.setCurrentItem(0, true)
        }
        
        tabEnhance.setOnClickListener {
            viewPager.setCurrentItem(1, true)
        }
        
        // ViewPager 페이지 변경 리스너
        viewPager.registerOnPageChangeCallback(object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                // 레이아웃이 완료된 후에 인디케이터 위치 계산
                tabIndicator.post {
                    updateTabSelection(position)
                }
            }
        })
        
        // 초기 인디케이터 위치 설정
        tabIndicator.post {
            updateTabSelection(0)
        }
    }
    
    // Fragment에 진행률 업데이트 전달
    fun updateProgressInFragment(progress: Int, stage: String, message: String) {
        // Meitu 보정은 EnhanceFragment에, PhotoGuard는 CameraFragment에 전달
        if (isMeituMode) {
            enhanceFragment?.updateProgress(progress, stage, message)
        } else {
            cameraFragment?.updateProgress(progress, stage, message)
        }
    }
    
    // Fragment에 상태 업데이트 전달
    fun updateStatusInFragment(message: String) {
        // Meitu 보정은 EnhanceFragment에, PhotoGuard는 CameraFragment에 전달
        if (isMeituMode) {
            enhanceFragment?.updateStatus(message)
        } else {
            cameraFragment?.updateStatus(message)
        }
    }
    
    // Fragment에 처리 완료 이미지 표시
    fun showProcessedImageInFragment(uri: Uri) {
        // Meitu 보정은 EnhanceFragment에, PhotoGuard는 CameraFragment에 전달
        if (isMeituMode) {
            enhanceFragment?.showProcessedImage(uri)
        } else {
            cameraFragment?.showImagePreview(uri)
        }
    }
    
    // Fragment에 진행률 숨기기
    fun hideProgressInFragment() {
        // Meitu 보정은 EnhanceFragment에, PhotoGuard는 CameraFragment에 전달
        if (isMeituMode) {
            enhanceFragment?.hideProgress()
        } else {
            cameraFragment?.hideProgress()
        }
    }
    
    private fun updateTabSelection(position: Int) {
        // 폰트 로드
        val regularFont = ResourcesCompat.getFont(this, R.font.paperlogy_4regular)
        
        // 인디케이터 이동할 위치 계산
        val targetContainer = if (position == 0) tabCameraContainer else tabEnhanceContainer
        
        // 부모 컨테이너 기준으로 위치 계산
        val parent = tabIndicator.parent as? View ?: return
        val containerX = targetContainer.left - parent.left
        val targetX = containerX + (targetContainer.width / 2f) - (tabIndicator.width / 2f)
        
        // 애니메이션으로 인디케이터 이동
        tabIndicator.animate()
            .translationX(targetX)
            .setDuration(300)
            .setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())
            .start()
        
        if (position == 0) {
            // 카메라 탭 선택
            tabCamera.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
            tabCamera.typeface = regularFont
            tabEnhance.setTextColor(ContextCompat.getColor(this, R.color.blue_gray))
            tabEnhance.typeface = regularFont
        } else {
            // 보정 탭 선택
            tabEnhance.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
            tabEnhance.typeface = regularFont
            tabCamera.setTextColor(ContextCompat.getColor(this, R.color.blue_gray))
            tabCamera.typeface = regularFont
        }
    }
    
    private fun processMeituEnhancementInternal(style: String? = null, protect: Boolean? = null) {
        val uri = selectedImageUri ?: return
        
        val selectedStyle = style ?: (spinnerFilter?.selectedItem as? String) ?: meituStyles[0]
        val protectEnabled = protect ?: (checkboxProtect?.isChecked ?: true)
        val protectionBudget = 0.07
        
        Log.d(TAG, "[Meitu] 보정 시작 - 스타일: $selectedStyle, 보호: $protectEnabled")
        
        updateStatus("⏳ Meitu 보정 처리 중...")
        
        // 포그라운드에서 처리 시작
        isProcessingInForeground = true
        pendingProcessingData = PendingProcessingData(
            uri,
            isMeitu = true,
            meituStyle = selectedStyle,
            meituProtect = protectEnabled,
            protectionBudget = protectionBudget
        )
        
        // 포그라운드 처리 시작
        processInForeground(uri, isMeitu = true, selectedStyle, protectEnabled, protectionBudget)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // 생명주기 관찰자 제거
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appLifecycleObserver)
        // 진행 중인 작업 취소
        currentProcessingJob?.cancel()
        // 카메라 리소스 해제
        cameraExecutor.shutdown()
    }
    
    /**
     * 카메라 시작 (Fragment에서 처리하므로 제거)
     */
    
    /**
     * 사진 촬영
     */
    private fun takePhoto() {
        val imageCapture = imageCapture ?: run {
            Log.e(TAG, "[Camera] ImageCapture가 초기화되지 않았습니다.")
            Toast.makeText(this, "카메라가 준비되지 않았습니다.", Toast.LENGTH_SHORT).show()
            return
        }
        
        // 출력 파일 생성
        val photoFile = File(
            getExternalFilesDir(null),
            "photo_${System.currentTimeMillis()}.jpg"
        )
        
        val outputFileOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        
        imageCapture.takePicture(
            outputFileOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val savedUri = Uri.fromFile(photoFile)
                    runOnUiThread {
                        Log.d(TAG, "[Camera] 사진 촬영 완료: $savedUri")
                        selectedImageUri = savedUri
                        processSelectedImage(savedUri)
                    }
                }
                
                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "[Camera] 사진 촬영 실패", exception)
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, "사진 촬영에 실패했습니다.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
    
    private fun setupClickListeners() {
        // Fragment에서 호출하므로 여기서는 제거
    }
    
    // Fragment에서 호출할 수 있는 메서드들
    fun openGallery() {
        isMeituMode = false
        
        if (!checkPermissions()) {
            requestPermissions()
            return
        }
        
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        imagePickerLauncher.launch(intent)
    }
    
    fun processSelectedImageFromFragment(uri: Uri) {
        selectedImageUri = uri
        isMeituMode = false
        
        // 먼저 이미지 미리보기 표시
        cameraFragment?.showImagePreview(uri)
        
        // PhotoGuard 보호 처리
        processSelectedImage(uri)
    }
    
    fun processMeituEnhancementFromFragment(uri: Uri, style: String, protect: Boolean) {
        selectedImageUri = uri
        isMeituMode = true
        
        // 기존 processMeituEnhancement 로직 호출
        processMeituEnhancementInternal(style, protect)
    }
    
    /**
     * Meitu 보정을 위한 갤러리 열기
     */
    /**
     * Meitu 보정을 위한 갤러리 열기
     * 
     * 중요: 이 함수는 Meitu 보정 모드를 활성화하고 갤러리를 엽니다.
     * 이미지 선택 후에는 PhotoGuard 보호가 적용되지 않고, 필터 선택 UI만 표시됩니다.
     */
    private fun openGalleryForMeitu() {
        // Meitu 모드를 먼저 설정 (권한 요청 전에 설정)
        isMeituMode = true
        Log.d(TAG, "[Meitu] Meitu 보정 모드 활성화 - isMeituMode: $isMeituMode")
        
        // 권한 재확인 (Android 13+에서는 READ_MEDIA_IMAGES 필요)
        if (!checkPermissions()) {
            Log.w(TAG, "[Meitu] 권한이 없습니다. 권한을 요청합니다.")
            requestPermissions()
            return
        }
        
        // 갤러리 열기
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        imagePickerLauncher.launch(intent)
    }
    
    /**
     * Meitu 필터 선택 UI 표시 (Fragment에서 처리하므로 제거)
     */
    private fun showMeituFilterSelection(uri: Uri) {
        // Fragment에서 처리하므로 여기서는 로그만 출력
        Log.d(TAG, "[Meitu] showMeituFilterSelection 호출 - Fragment에서 처리")
        selectedImageUri = uri
    }
    
    /**
     * 얼굴 감지 수행 (미리보기용)
     */
    fun detectFacesForPreview(uri: Uri, onResult: (FaceDetectionResponse?) -> Unit) {
        lifecycleScope.launch(Dispatchers.IO) {
            detectFacesForPreviewInternal(uri, onResult)
        }
    }
    
    private suspend fun detectFacesForPreviewInternal(uri: Uri, onResult: (FaceDetectionResponse?) -> Unit) = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "[Face Detection] 얼굴 감지 시작: $uri")
            
            // 임시 사본 파일 생성
            val copyFile = createTempCopy(uri)
            if (copyFile == null) {
                throw Exception("임시 파일 생성에 실패했습니다.")
            }
            
            // 서버로 얼굴 감지 요청
            val requestFile = copyFile.asRequestBody("image/jpeg".toMediaTypeOrNull())
            val multipartBody = MultipartBody.Part.createFormData("file", copyFile.name, requestFile)
            
            val response = RetrofitClient.apiService.detectFaces(multipartBody)
            
            if (response.isSuccessful) {
                val faceResponse = response.body()
                if (faceResponse != null) {
                    Log.d(TAG, "[Face Detection] 얼굴 감지 완료: ${faceResponse.numFaces}개")
                    
                    // UI 업데이트 (Fragment에서 처리)
                    withContext(Dispatchers.Main) {
                        // 상태 메시지 업데이트
                        if (faceResponse.numFaces > 0) {
                            updateStatus("✓ ${faceResponse.numFaces}개의 얼굴이 감지되었습니다. 필터를 선택하고 '✨ 보정 시작' 버튼을 눌러주세요.")
                        } else {
                            updateStatus("⚠ 얼굴이 감지되지 않았습니다. 전체 배경에 스타일이 적용됩니다.")
                        }
                        
                        // 얼굴 감지 결과를 콜백으로 전달
                        onResult(faceResponse)
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onResult(null)
                    }
                    throw Exception("서버 응답이 비어있습니다.")
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "[Face Detection] 서버 오류: $errorBody")
                throw HttpException(response)
            }
            
            // 임시 파일 정리
            copyFile.delete()
            
        } catch (e: HttpException) {
            Log.e(TAG, "[Face Detection] HTTP 오류", e)
            withContext(Dispatchers.Main) {
                onResult(null)
            }
            // 예외를 다시 던지지 않고 null 반환
        } catch (e: Exception) {
            Log.e(TAG, "[Face Detection] 얼굴 감지 실패", e)
            withContext(Dispatchers.Main) {
                onResult(null)
            }
            // 예외를 다시 던지지 않고 null 반환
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
                Log.d(TAG, "[Permission] READ_MEDIA_IMAGES 권한 필요")
            }
        } else {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                Log.d(TAG, "[Permission] READ_EXTERNAL_STORAGE 권한 필요")
            }
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                Log.d(TAG, "[Permission] WRITE_EXTERNAL_STORAGE 권한 필요")
            }
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionsToRequest.add(Manifest.permission.CAMERA)
            Log.d(TAG, "[Permission] CAMERA 권한 필요")
        }

        if (permissionsToRequest.isNotEmpty()) {
            Log.d(TAG, "[Permission] 권한 요청 시작: ${permissionsToRequest.joinToString(", ")}")
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            Log.d(TAG, "[Permission] 모든 권한이 이미 허용되어 있습니다.")
        }
    }
    
    /**
     * 권한 설정 화면으로 이동하는 다이얼로그 표시
     */
    private fun showPermissionSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle("권한 필요")
            .setMessage("앱을 사용하려면 카메라 및 갤러리 접근 권한이 필요합니다.\n\n설정에서 권한을 허용해주세요.")
            .setPositiveButton("설정으로 이동") { _, _ ->
                openAppSettings()
            }
            .setNegativeButton("취소") { _, _ ->
                updateStatus("✗ 권한이 필요합니다", isError = true)
                Toast.makeText(this, "권한이 필요합니다.", Toast.LENGTH_SHORT).show()
            }
            .setCancelable(false)
            .show()
    }
    
    /**
     * 앱 설정 화면으로 이동
     */
    private fun openAppSettings() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(intent)
            Log.d(TAG, "[Permission] 앱 설정 화면으로 이동")
        } catch (e: Exception) {
            Log.e(TAG, "[Permission] 설정 화면 열기 실패", e)
            Toast.makeText(this, "설정 화면을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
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
        // 권한 재확인 (카메라 권한 필요)
        if (!checkPermissions()) {
            Log.w(TAG, "[PhotoGuard] 카메라 권한이 없습니다. 권한을 요청합니다.")
            requestPermissions()
            return
        }
        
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

    /**
     * 선택된 이미지 처리 (자동 트리거)
     */
    /**
     * 선택된 이미지 처리 (PhotoGuard 보호 적용)
     * 포그라운드에서 처리 시작, 백그라운드 전환 시에만 서비스로 전환
     */
    private fun processSelectedImage(uri: Uri) {
        // Meitu 모드 확인 (안전장치)
        if (isMeituMode) {
            Log.w(TAG, "[PhotoGuard] 경고: Meitu 모드인데 processSelectedImage가 호출되었습니다. 무시합니다.")
            Log.w(TAG, "[PhotoGuard] Meitu 보정 모드에서는 showMeituFilterSelection을 사용해야 합니다.")
            return
        }
        
        Log.d(TAG, "[PhotoGuard] processSelectedImage 호출 - 포그라운드 처리 시작")
        
        // 이미지 미리보기는 이미 showImagePreview에서 표시됨
        isMeituMode = false
        updateStatus("⏳ 이미지 처리 준비 중...")
        
        // 포그라운드에서 처리 시작
        isProcessingInForeground = true
        pendingProcessingData = PendingProcessingData(uri, isMeitu = false)
        
        // 포그라운드 처리 시작
        processInForeground(uri, isMeitu = false)
    }
    
    /**
     * 포그라운드에서 이미지 처리
     */
    private fun processInForeground(uri: Uri, isMeitu: Boolean, style: String? = null, protect: Boolean = false, protectionBudget: Double = 0.07) {
        isProcessingInForeground = true
        
        currentProcessingJob = lifecycleScope.launch {
            try {
                if (isMeitu) {
                    processMeituInForeground(uri, style ?: "눈내리는밤", protect, protectionBudget)
                } else {
                    processPhotoGuardInForeground(uri)
                }
            } catch (e: CancellationException) {
                Log.d(TAG, "[Processing] 처리 취소됨")
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "[Processing] 처리 중 오류 발생", e)
                withContext(Dispatchers.Main) {
                    handleError(e)
                }
            } finally {
                isProcessingInForeground = false
                currentProcessingJob = null
                pendingProcessingData = null
            }
        }
    }
    
    /**
     * PhotoGuard 포그라운드 처리
     */
    private suspend fun processPhotoGuardInForeground(uri: Uri) {
                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 이미지 처리 준비 중...")
                    updateStatusInFragment("⏳ 이미지 처리 준비 중...")
                    updateProgressInFragment(0, "준비 중", "이미지 준비 중...")
                }

                // 1단계: 원본 이미지를 갤러리에 저장 (10%)
                val savedUri = saveImageToGallery(uri, isOriginal = true)
                if (savedUri == null) {
                    throw Exception("원본 이미지 갤러리 저장에 실패했습니다.")
                }
                originalImageUri = savedUri
                Log.d(TAG, "[PhotoGuard] 원본 갤러리 저장: $savedUri")

                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 사진 처리 중 (1/4)...")
                    updateStatusInFragment("⏳ 사진 처리 중 (1/4)...")
                    updateProgressInFragment(10, "처리 중", "원본 이미지 저장 완료")
                }

                // 2단계: 임시 사본 파일 생성 (25%)
                val copyFile = createTempCopy(uri)
                if (copyFile == null) {
                    throw Exception("임시 파일 생성에 실패했습니다.")
                }
                tempCopyFile = copyFile
                Log.d(TAG, "[PhotoGuard] 사본 생성: ${copyFile.absolutePath}")

                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 사진 처리 중 (2/4)...")
                    updateStatusInFragment("⏳ 사진 처리 중 (2/4)...")
                    updateProgressInFragment(25, "처리 중", "서버로 전송 중...")
                }

                // 3단계: 서버로 전송 및 처리 (50%)
                val processedImagePath = sendToServer(copyFile)
                Log.d(TAG, "[PhotoGuard] 서버 응답: $processedImagePath")

                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 사진 처리 중 (3/4)...")
                    updateStatusInFragment("⏳ 사진 처리 중 (3/4)...")
                    updateProgressInFragment(50, "처리 중", "서버에서 이미지 처리 중...")
                }
                
                // 4단계: 처리된 이미지 다운로드 (75%)
                withContext(Dispatchers.Main) {
                    updateStatus("⏳ 사진 처리 중 (4/4)...")
                    updateStatusInFragment("⏳ 사진 처리 중 (4/4)...")
                    updateProgressInFragment(75, "처리 중", "이미지 다운로드 중...")
                }

                // 4단계: 처리된 이미지 다운로드 및 갤러리 저장 (75% → 90%)
                val protectedImageUri = downloadAndSaveProtectedImage(processedImagePath)
                if (protectedImageUri == null) {
                    throw Exception("보호 이미지 저장에 실패했습니다.")
                }
                Log.d(TAG, "[PhotoGuard] 보호 이미지 갤러리 저장: $protectedImageUri")

                withContext(Dispatchers.Main) {
                    updateProgressInFragment(90, "처리 중", "이미지 저장 중...")
                }

                // 5단계: 원본 이미지 삭제
                deleteOriginalImage(savedUri)
                Log.d(TAG, "[PhotoGuard] 원본 이미지 삭제 완료")

                // 6단계: 임시 파일 정리
                cleanupTempFiles()

                // 7단계: UI 최종 업데이트
                withContext(Dispatchers.Main) {
                    updateProgressInFragment(100, "완료", "보호 처리가 완료되었습니다!")
                    updateStatus("✓ 보호 완료! 갤러리에 저장됨")
                    updateStatusInFragment("✓ 보호 완료! 갤러리에 저장됨")
                    
                    // 완료 후 잠시 대기 후 프로그레스바 숨기기
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        hideProgressInFragment()
                    }, 1000)
                    
                    // 처리된 이미지 미리보기 표시
                    showProcessedImageInFragment(protectedImageUri)

                    Toast.makeText(
                        this@MainActivity,
                        "보호 처리가 완료되었습니다!",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                Log.d(TAG, "[PhotoGuard] 전체 프로세스 완료")
    }
    
    /**
     * 백그라운드 서비스로 전환
     */
    private fun switchToBackgroundService() {
        val data = pendingProcessingData ?: return
        
        Log.d(TAG, "[Background] 백그라운드 서비스로 전환 시작")
        
        // 현재 작업 취소
        currentProcessingJob?.cancel()
        isProcessingInForeground = false
        
        // 백그라운드 서비스 시작
        val serviceIntent = Intent(this, ImageProcessingService::class.java).apply {
            if (data.isMeitu) {
                action = ImageProcessingService.ACTION_START_MEITU
                putExtra(ImageProcessingService.EXTRA_IMAGE_URI, data.imageUri.toString())
                putExtra(ImageProcessingService.EXTRA_MEITU_STYLE, data.meituStyle ?: "눈내리는밤")
                putExtra(ImageProcessingService.EXTRA_MEITU_PROTECT, data.meituProtect)
                putExtra(ImageProcessingService.EXTRA_PROTECTION_BUDGET, data.protectionBudget)
            } else {
                action = ImageProcessingService.ACTION_START_PROCESSING
                putExtra(ImageProcessingService.EXTRA_IMAGE_URI, data.imageUri.toString())
            }
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
                }
        
        runOnUiThread {
            updateStatus("✓ 백그라운드에서 처리 중입니다. 알림을 확인하세요.")
            // 버튼은 항상 활성화 상태 (카메라 미리보기 모드에서는 버튼이 항상 표시됨)
            
            Toast.makeText(
                this@MainActivity,
                "백그라운드에서 처리 중입니다. 완료되면 알림이 표시됩니다.",
                Toast.LENGTH_LONG
            ).show()
        }
        
        pendingProcessingData = null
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
            // PhotoGuard 처리는 시간이 오래 걸릴 수 있으므로 타임아웃을 길게 설정 - 20분
            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)  // 연결 타임아웃: 60초
                .readTimeout(1200, java.util.concurrent.TimeUnit.SECONDS)     // 읽기 타임아웃: 1200초 (20분)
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
     * 상태 메시지 업데이트 (Fragment에서 처리하므로 제거)
     */
    private fun updateStatus(message: String, isError: Boolean = false) {
        // Fragment에서 처리하므로 여기서는 로그만 출력
        Log.d(TAG, "[Status] $message")
    }

    /**
     * Meitu 보정 처리
     * 포그라운드에서 처리 시작, 백그라운드 전환 시에만 서비스로 전환
     */
    private fun processMeituEnhancement() {
        val selectedStyle = spinnerFilter?.selectedItem as? String ?: meituStyles[0]
        val protectEnabled = checkboxProtect?.isChecked ?: true
        processMeituEnhancementInternal(selectedStyle, protectEnabled)
    }
    
    /**
     * Meitu 포그라운드 처리
     */
    private suspend fun processMeituInForeground(
        uri: Uri,
        style: String,
        protect: Boolean,
        protectionBudget: Double
    ) {
        withContext(Dispatchers.Main) {
            updateStatus("⏳ Meitu 보정 처리 중...")
            updateStatusInFragment("⏳ Meitu 보정 처리 중...")
            updateProgressInFragment(0, "보정 준비 중", "이미지 준비 중...")
        }
                
                // 임시 사본 파일 생성
                val copyFile = createTempCopy(uri)
                if (copyFile == null) {
                    throw Exception("임시 파일 생성에 실패했습니다.")
                }
                tempCopyFile = copyFile
                
                withContext(Dispatchers.Main) {
                    updateStatus("⏳ Meitu 보정 처리 중 (1/2)...")
                    updateStatusInFragment("⏳ Meitu 보정 처리 중 (1/2)...")
                    updateProgressInFragment(20, "보정 중", "서버로 전송 중...")
                }
                
        // 서버로 전송 및 request_id 받기
        val (processedImagePath, requestId) = sendToMeituServer(copyFile, style, protect)
                        Log.d(TAG, "[Meitu] 서버 응답: $processedImagePath, Request ID: $requestId")
                        
        // 진행률 폴링 (서버에서 받은 진행률을 그대로 사용 - inpainting 비율 반영)
        var progress = 10
        var lastProgress = 0
        var stage = "처리 시작"
        
        while (progress < 100) {
            try {
                delay(500) // 0.5초마다 폴링 (취소 시 자동으로 CancellationException 발생)
                val progressResponse = RetrofitClient.apiService.getMeituProgress(requestId)
                if (progressResponse.isSuccessful) {
                    val progressData = progressResponse.body()
                    if (progressData != null) {
                        // 서버에서 받은 진행률을 그대로 사용 (inpainting 비율이 이미 반영됨)
                        progress = progressData.progress
                        stage = progressData.stage
                        val message = progressData.message ?: ""
                        
                        // 진행률이 업데이트된 경우에만 UI 업데이트
                        if (progress != lastProgress) {
                            withContext(Dispatchers.Main) {
                                updateStatus("⏳ Meitu 보정 처리 중 ($progress%)...")
                                updateStatusInFragment("⏳ Meitu 보정 처리 중 ($progress%)...")
                                updateProgressInFragment(progress, stage, message)
                            }
                            lastProgress = progress
                        }
                        
                        if (progress >= 100) {
                            break
                        }
                    }
                } else if (progressResponse.code() == 404) {
                    // 요청 ID를 찾을 수 없음 (오류 발생)
                    Log.e(TAG, "[Meitu] 진행률 조회 실패: 요청 ID를 찾을 수 없습니다.")
                    throw Exception("서버에서 요청을 찾을 수 없습니다.")
                }
            } catch (e: CancellationException) {
                // 코루틴 취소 시 예외를 다시 던져서 정상적으로 취소 처리
                Log.d(TAG, "[Meitu] 처리 취소됨")
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "[Meitu] 진행률 조회 실패: ${e.message}")
                // 진행률 조회 실패해도 계속 시도 (최대 10회)
                delay(1000) // 1초 대기 후 재시도
            }
        }
        
        withContext(Dispatchers.Main) {
            updateStatus("⏳ 처리된 이미지 다운로드 중...")
            updateStatusInFragment("⏳ 처리된 이미지 다운로드 중...")
            updateProgressInFragment(95, "다운로드 중", "이미지 다운로드 중...")
        }
                        
        // 처리된 이미지 다운로드 및 갤러리 저장
                        val enhancedImageUri = downloadAndSaveEnhancedImage(processedImagePath)
                        if (enhancedImageUri == null) {
                            throw Exception("보정 이미지 저장에 실패했습니다.")
                        }
                        Log.d(TAG, "[Meitu] 보정 이미지 갤러리 저장: $enhancedImageUri")
                        
                        // 임시 파일 정리
                        cleanupTempFiles()
                        
                        // UI 최종 업데이트
                        withContext(Dispatchers.Main) {
                            updateProgressInFragment(100, "완료", "보정 처리가 완료되었습니다!")
                            
                            // 상태 초기화 (다음 이미지 선택을 위해)
                            isMeituMode = false
                            selectedImageUri = null
                            tempCopyFile = null
                            
                            updateStatus("✓ Meitu 보정 완료! 갤러리에 저장됨")
                            updateStatusInFragment("✓ Meitu 보정 완료! 갤러리에 저장됨")
                            
                            // 완료 후 잠시 대기 후 프로그레스바 숨기기
                            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                hideProgressInFragment()
                            }, 1000)
                            hideProgressInFragment()
                            
                            // 보정된 이미지 미리보기 표시 (EnhanceFragment에)
                            enhanceFragment?.showProcessedImage(enhancedImageUri)
                            
                            Toast.makeText(
                                this@MainActivity,
                                "Meitu 보정이 완료되었습니다!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        
                        Log.d(TAG, "[Meitu] 전체 프로세스 완료")
    }
    
    /**
     * Meitu 서버로 이미지 전송
     */
    private suspend fun sendToMeituServer(
        file: File?,
        style: String,
        protect: Boolean
    ): Pair<String, Int> = withContext(Dispatchers.IO) {
        if (file == null || !file.exists()) {
            throw Exception("임시 파일이 존재하지 않습니다.")
        }
        
        try {
            Log.d(TAG, "[Meitu] 서버 전송 시작...")
            Log.d(TAG, "[Meitu] 스타일: $style, 보호: $protect")
            
            val requestFile = file.asRequestBody("image/jpeg".toMediaTypeOrNull())
            val multipartBody = MultipartBody.Part.createFormData("file", file.name, requestFile)
            
            // protect 값 명시적으로 전달 (false도 전달되도록)
            Log.d(TAG, "[Meitu] API 호출 파라미터 - protect: $protect (타입: ${protect::class.java.simpleName})")
            val response = RetrofitClient.apiService.meituProtect(
                file = multipartBody,
                style = style,
                protect = protect,  // 명시적으로 전달
                protectionBudget = 0.07
            )
            
            if (response.isSuccessful) {
                val meituResponse = response.body()
                if (meituResponse != null) {
                    // "processing" 또는 "success" 상태 모두 허용
                    if (meituResponse.status == "success" || meituResponse.status == "processing") {
                        val resultPath = meituResponse.resultPath
                        val requestId = meituResponse.requestId
                        if (resultPath != null && requestId > 0) {
                            Log.d(TAG, "[Meitu] 서버 응답 성공: $resultPath")
                            Log.d(TAG, "[Meitu] 요청 ID: $requestId")
                            Log.d(TAG, "[Meitu] 상태: ${meituResponse.status}")
                            Log.d(TAG, "[Meitu] 보호율: ${meituResponse.protectionScore}")
                            Log.d(TAG, "[Meitu] 처리 시간: ${meituResponse.processingTime}")
                            
                            // result_path가 /static/로 시작하는지 확인하고 로그
                            val normalizedResultPath = if (resultPath.startsWith("/static/")) {
                                resultPath
                            } else if (resultPath.startsWith("/")) {
                                "/static$resultPath"
                            } else {
                                "/static/$resultPath"
                            }
                            Log.d(TAG, "[Meitu] 정규화된 result_path: $normalizedResultPath")
                            
                            return@withContext Pair(normalizedResultPath, requestId)
                        } else {
                            throw Exception("서버 응답에 result_path 또는 request_id가 없습니다.")
                        }
                    } else {
                        throw Exception("서버 처리 실패: ${meituResponse.status}")
                    }
                } else {
                    throw Exception("서버 응답이 비어있습니다.")
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e(TAG, "[Meitu] 서버 오류: $errorBody")
                throw HttpException(response)
            }
        } catch (e: HttpException) {
            Log.e(TAG, "[Meitu] HTTP 오류", e)
            throw Exception("서버 통신 오류: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "[Meitu] 서버 전송 실패", e)
            throw Exception("서버 전송 실패: ${e.message}")
        }
    }
    
    /**
     * 보정된 이미지 다운로드 및 갤러리 저장
     */
    private suspend fun downloadAndSaveEnhancedImage(imagePath: String): Uri? = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "[Meitu] 이미지 다운로드 시작: $imagePath")
            
            // 경로 정규화: 항상 /static/ 경로로 변환
            val normalizedPath = when {
                imagePath.startsWith("http://") || imagePath.startsWith("https://") -> {
                    // 전체 URL인 경우 그대로 사용
                    imagePath
                }
                imagePath.startsWith("/static/") -> {
                    // 이미 /static/로 시작하면 그대로 사용
                    imagePath
                }
                imagePath.startsWith("/") -> {
                    // /로 시작하지만 /static/이 아니면 /static/ 추가
                    if (!imagePath.startsWith("/static")) {
                        "/static$imagePath"
                    } else {
                        imagePath
                    }
                }
                else -> {
                    // 상대 경로인 경우 /static/ 추가
                    "/static/$imagePath"
                }
            }
            
            // 서버에서 이미지 다운로드
            val imageUrl = when {
                normalizedPath.startsWith("http://") || normalizedPath.startsWith("https://") -> normalizedPath
                normalizedPath.startsWith("/") -> "${RetrofitClient.BASE_URL}$normalizedPath"
                else -> "${RetrofitClient.BASE_URL}/$normalizedPath"
            }
            
            Log.d(TAG, "[Meitu] 원본 경로: $imagePath")
            Log.d(TAG, "[Meitu] 정규화된 경로: $normalizedPath")
            Log.d(TAG, "[Meitu] 최종 이미지 URL: $imageUrl")
            
            val request = okhttp3.Request.Builder()
                .url(imageUrl)
                .build()
            
            // 타임아웃 설정 (Meitu 처리는 시간이 오래 걸릴 수 있음) - 20분
            val client = okhttp3.OkHttpClient.Builder()
                .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(1200, java.util.concurrent.TimeUnit.SECONDS)  // 20분 = 1200초
                .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            // 파일이 생성될 때까지 재시도 (최대 240번, 10초 간격 = 최대 40분 대기)
            // 진행률 폴링 없이 이미지 다운로드 재시도로 완료 확인 (통신 최소화)
            var response: okhttp3.Response? = null
            var retryCount = 0
            val maxRetries = 240  // 최대 40분 대기 (10초 * 240 = 2400초 = 40분)
            val retryDelay = 10000L  // 10초 간격 (통신 최소화)
            
            while (retryCount < maxRetries) {
                response = client.newCall(request).execute()
                
                if (response.isSuccessful) {
                    Log.d(TAG, "[Meitu] 이미지 다운로드 성공 (재시도: $retryCount)")
                    break
                } else if (response.code == 404) {
                    // 파일이 아직 생성되지 않음, 재시도 (진행률 폴링 없이 여기서 대기)
                    response.body?.close()
                    retryCount++
                    if (retryCount < maxRetries) {
                        // 60초마다만 로그 출력 (로그 최소화)
                        if (retryCount % 6 == 0) {
                            Log.d(TAG, "[Meitu] 이미지 처리 대기 중... (${retryCount * retryDelay / 1000}초 경과)")
                        }
                        kotlinx.coroutines.delay(retryDelay) // 10초 대기 (통신 최소화)
                        continue
                    } else {
                        throw Exception("이미지 다운로드 실패: 파일을 찾을 수 없습니다 (404). 서버에서 이미지 처리가 완료되지 않았을 수 있습니다. (최대 ${maxRetries * retryDelay / 1000}초 대기)")
                    }
                } else {
                    response.body?.close()
                    throw Exception("이미지 다운로드 실패: ${response.code}")
                }
            }
            
            if (response == null || !response.isSuccessful) {
                response?.body?.close()
                throw Exception("이미지 다운로드 실패: 최대 재시도 횟수 초과 (${maxRetries}번)")
            }
            
            val imageBytes = response.body?.use { it.bytes() }
            if (imageBytes == null || imageBytes.isEmpty()) {
                throw Exception("이미지 데이터가 비어있습니다.")
            }
            
            // 비트맵으로 변환하여 갤러리에 저장
            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            if (bitmap == null) {
                throw Exception("비트맵 디코딩 실패")
            }
            
            val contentValues = ContentValues().apply {
                put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    "Meitu_보정_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.jpg"
                )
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
                
                Log.d(TAG, "[Meitu] 보정 이미지 갤러리 저장 성공: $it")
                return@withContext it
            }
            
            null
        } catch (e: Exception) {
            Log.e(TAG, "[Meitu] 이미지 다운로드/저장 실패", e)
            throw Exception("보정 이미지 저장 실패: ${e.message}")
        }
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

