package com.example.photoguardapp

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraFragment : Fragment() {
    
    private lateinit var cameraPreview: PreviewView
    private lateinit var imagePreview: FaceDetectionImageView
    private lateinit var btnCapture: ImageButton
    private lateinit var btnGallery: ImageButton
    private lateinit var btnCameraSwitch: ImageButton
    private lateinit var statusText: TextView
    private lateinit var layoutProgress: LinearLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var progressStageText: TextView
    private lateinit var progressPercentText: TextView
    private lateinit var progressMessageText: TextView
    
    private var cameraExecutor: ExecutorService? = null
    private var imageCapture: ImageCapture? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var isFrontCamera = false
    
    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data: Intent? = result.data
            val uri = data?.data
            if (uri != null) {
                // 미리보기 표시
                showImagePreview(uri)
                
                // MainActivity에 전달하여 PhotoGuard 처리
                (activity as? MainActivity)?.processSelectedImageFromFragment(uri)
            }
        }
    }
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_camera, container, false)
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cameraPreview = view.findViewById(R.id.cameraPreview)
        imagePreview = view.findViewById(R.id.imagePreview)
        btnCapture = view.findViewById(R.id.btnCapture)
        btnGallery = view.findViewById(R.id.btnGallery)
        btnCameraSwitch = view.findViewById(R.id.btnCameraSwitch)
        statusText = view.findViewById(R.id.statusText)
        layoutProgress = view.findViewById(R.id.layoutProgress)
        progressBar = view.findViewById(R.id.progressBar)
        progressStageText = view.findViewById(R.id.progressStageText)
        progressPercentText = view.findViewById(R.id.progressPercentText)
        progressMessageText = view.findViewById(R.id.progressMessageText)

        cameraExecutor = Executors.newSingleThreadExecutor()

        // 카메라 미리보기 컨테이너의 높이를 3:4 비율로 설정
        setupCameraPreviewAspectRatio(view)

        setupClickListeners()

        if (checkPermissions()) {
            startCamera()
        } else {
            requestPermissions()
        }
    }

    private fun setupCameraPreviewAspectRatio(view: View) {
        val cameraPreviewContainer = view.findViewById<ViewGroup>(R.id.cameraPreviewContainer)
        val imagePreviewContainer = view.findViewById<ViewGroup>(R.id.imagePreviewContainer)
        
        cameraPreviewContainer.post {
            val displayMetrics = resources.displayMetrics
            val screenWidth = displayMetrics.widthPixels
            val screenHeight = displayMetrics.heightPixels
            val density = displayMetrics.density
            
            // 좌우 마진과 패딩 계산
            val marginDp = 16f // 좌우 마진 16dp
            val paddingDp = 2f // 패딩 2dp
            val marginPx = (marginDp * density).toInt() * 2 // 좌우 마진
            val paddingPx = (paddingDp * density).toInt() * 2 // 좌우 패딩
            val availableWidth = screenWidth - marginPx - paddingPx
            
            // 상단 바, AI 텍스트, 하단 버튼 영역 높이 계산
            val topBarHeight = resources.getDimensionPixelSize(R.dimen.top_bar_height)
            val aiTextHeight = (32 * density).toInt() // AI 텍스트 영역 (대략)
            val bottomButtonHeight = resources.getDimensionPixelSize(R.dimen.bottom_button_area_height)
            val bottomTabHeight = resources.getDimensionPixelSize(R.dimen.bottom_tab_height)
            val topMargin = (16 * density).toInt() // 상단 마진
            val bottomMargin = (24 * density).toInt() // 하단 마진
            
            // 사용 가능한 세로 공간 계산
            val availableHeight = screenHeight - topBarHeight - aiTextHeight - bottomButtonHeight - bottomTabHeight - topMargin - bottomMargin
            
            // 사용 가능한 공간을 최대한 활용 (공백 최소화)
            // 일반적으로 많이 사용하는 비율: 9:16 (인스타그램 스토리, 틱톡 등)
            // 가로:세로 = 9:16이므로, 세로 = (가로 * 16) / 9
            val targetHeightByWidth = (availableWidth * 16) / 9
            
            // 사용 가능한 공간을 최대한 활용
            // 공백을 최소화하기 위해 사용 가능한 높이를 우선 사용
            val targetHeight = if (availableHeight > 0) {
                // 사용 가능한 높이와 계산된 높이 중 작은 값 사용 (공백 최소화)
                minOf(targetHeightByWidth, availableHeight)
            } else {
                targetHeightByWidth
            }
            
            // 카메라 미리보기 컨테이너 높이 설정
            val cameraLayoutParams = cameraPreviewContainer.layoutParams
            cameraLayoutParams.height = targetHeight
            cameraPreviewContainer.layoutParams = cameraLayoutParams
            
            // 이미지 미리보기 컨테이너도 동일한 높이로 설정
            val imageLayoutParams = imagePreviewContainer.layoutParams
            imageLayoutParams.height = targetHeight
            imagePreviewContainer.layoutParams = imageLayoutParams
        }
    }
    
    private fun setupClickListeners() {
                btnCapture.setOnClickListener {
                    // 눌림 애니메이션 효과
                    btnCapture.animate()
                        .scaleX(0.9f)
                        .scaleY(0.9f)
                        .setDuration(100)
                        .withEndAction {
                            btnCapture.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(150)
                                .start()
                        }
                        .start()
                    
                    if (checkPermissions()) {
                        takePhoto()
                    } else {
                        requestPermissions()
                    }
                }
        
        btnGallery.setOnClickListener {
            // 갤러리 권한 확인
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        requireContext(),
                        android.Manifest.permission.READ_MEDIA_IMAGES
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    requestPermissions(
                        arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES),
                        REQUEST_GALLERY_PERMISSION
                    )
                    return@setOnClickListener
                }
            } else {
                if (ContextCompat.checkSelfPermission(
                        requireContext(),
                        android.Manifest.permission.READ_EXTERNAL_STORAGE
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    requestPermissions(
                        arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE),
                        REQUEST_GALLERY_PERMISSION
                    )
                    return@setOnClickListener
                }
            }
            
            // 갤러리 열기
            val intent = Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            galleryLauncher.launch(intent)
        }
        
        btnCameraSwitch.setOnClickListener {
            isFrontCamera = !isFrontCamera
            startCamera()
        }
    }
    
    private fun checkPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    private fun requestPermissions() {
        requestPermissions(
            arrayOf(Manifest.permission.CAMERA),
            REQUEST_CAMERA_PERMISSION
        )
    }
    
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CAMERA_PERMISSION && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else if (requestCode == REQUEST_GALLERY_PERMISSION && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            // 갤러리 권한 허용 후 갤러리 열기
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            galleryLauncher.launch(intent)
        }
    }
    
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        
        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()
                
                val preview = Preview.Builder()
                    .setTargetAspectRatio(AspectRatio.RATIO_16_9)
                    .build()
                    .also {
                        it.setSurfaceProvider(cameraPreview.surfaceProvider)
                    }
                
                imageCapture = ImageCapture.Builder()
                    .build()
                
                val cameraSelector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                
                try {
                    cameraProvider?.unbindAll()
                    cameraProvider?.bindToLifecycle(
                        viewLifecycleOwner,
                        cameraSelector,
                        preview,
                        imageCapture
                    )
                    
                    updateStatus("카메라 준비 완료")
                } catch (e: Exception) {
                    updateStatus("카메라 시작 실패")
                }
            } catch (e: Exception) {
                updateStatus("카메라 초기화 실패")
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }
    
    private fun takePhoto() {
        val imageCapture = imageCapture ?: return
        
        // 출력 파일 생성
        val photoFile = java.io.File(
            requireContext().getExternalFilesDir(null),
            "photo_${System.currentTimeMillis()}.jpg"
        )
        
        val outputFileOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        
        imageCapture.takePicture(
            outputFileOptions,
            cameraExecutor!!,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val savedUri = android.net.Uri.fromFile(photoFile)
                    requireActivity().runOnUiThread {
                        // 미리보기 표시
                        showImagePreview(savedUri)
                        
                        // MainActivity에 전달하여 PhotoGuard 처리
                        (activity as? MainActivity)?.processSelectedImageFromFragment(savedUri)
                    }
                }
                
                override fun onError(exception: ImageCaptureException) {
                    requireActivity().runOnUiThread {
                        updateStatus("사진 촬영 실패")
                        android.widget.Toast.makeText(
                            requireContext(),
                            "사진 촬영에 실패했습니다.",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }
    
    fun showImagePreview(uri: Uri) {
        view?.findViewById<ViewGroup>(R.id.cameraPreviewContainer)?.visibility = View.GONE
        view?.findViewById<ViewGroup>(R.id.imagePreviewContainer)?.visibility = View.VISIBLE
        imagePreview.visibility = View.VISIBLE
        
        Glide.with(this)
            .load(uri)
            .into(imagePreview)
    }
    
    fun showCameraPreview() {
        view?.findViewById<ViewGroup>(R.id.cameraPreviewContainer)?.visibility = View.VISIBLE
        view?.findViewById<ViewGroup>(R.id.imagePreviewContainer)?.visibility = View.GONE
        imagePreview.visibility = View.GONE
    }
    
    fun updateStatus(message: String) {
        statusText.text = message
    }
    
    fun updateProgress(progress: Int, stage: String, message: String) {
        // 프로그레스바가 처음 표시될 때만 애니메이션
        if (layoutProgress.visibility != View.VISIBLE) {
            layoutProgress.visibility = View.VISIBLE
            layoutProgress.alpha = 0f
            layoutProgress.animate()
                .alpha(1f)
                .setDuration(300)
                .setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())
                .start()
        }
        
        // 진행률 업데이트 (애니메이션과 함께)
        progressBar.progress = progress
        progressStageText.text = stage
        progressPercentText.text = "$progress%"
        progressMessageText.text = message
        
        // 프로그레스바 펄스 애니메이션 (로딩 중일 때만)
        if (progress < 100 && progressBar.animation == null) {
            val pulseAnimation = android.view.animation.AnimationUtils.loadAnimation(
                requireContext(),
                R.anim.progress_pulse
            )
            progressBar.startAnimation(pulseAnimation)
            // 진행 중일 때는 클릭 리스너 제거 (클릭해도 사라지지 않음)
            layoutProgress.setOnClickListener(null)
            layoutProgress.isClickable = false
        } else if (progress >= 100) {
            // 완료 시 애니메이션 제거
            progressBar.clearAnimation()
            // 완료되었을 때만 클릭 리스너 추가 (클릭하면 사라짐)
            layoutProgress.setOnClickListener {
                hideProgress()
            }
            layoutProgress.isClickable = true
        }
    }
    
    fun hideProgress() {
        if (layoutProgress.visibility == View.VISIBLE) {
            layoutProgress.animate()
                .alpha(0f)
                .setDuration(200)
                .setInterpolator(android.view.animation.AccelerateDecelerateInterpolator())
                .withEndAction {
                    layoutProgress.visibility = View.GONE
                    progressBar.clearAnimation()
                }
                .start()
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        cameraExecutor?.shutdown()
    }
    
    companion object {
        private const val REQUEST_CAMERA_PERMISSION = 100
        private const val REQUEST_GALLERY_PERMISSION = 101
    }
}

