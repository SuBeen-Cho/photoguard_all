package com.example.photoguardapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

class EnhanceFragment : Fragment() {
    
    private lateinit var imagePreviewArea: RelativeLayout
    private lateinit var imagePreview: FaceDetectionImageView
    private lateinit var emptyState: LinearLayout
    private lateinit var enhanceCardContainer: LinearLayout
    private lateinit var checkboxProtect: CheckBox
    private lateinit var btnStartEnhancement: Button
    private lateinit var layoutProgress: LinearLayout
    private lateinit var progressBar: android.widget.ProgressBar
    private lateinit var progressStageText: TextView
    private lateinit var progressPercentText: TextView
    private lateinit var progressMessageText: TextView
    private lateinit var statusText: TextView
    
    private var selectedImageUri: Uri? = null
    private var selectedEnhanceStyle: String? = null
    
    private val meituStyles = listOf(
        "모네풍",
        "우주",
        "눈내리는밤",
        "레트로 퓨쳐리즘"
    )
    
    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val data: Intent? = result.data
            val uri = data?.data
            if (uri != null) {
                selectedImageUri = uri
                showImagePreview(uri)
                updateStartButtonState()
            }
        }
    }
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_enhance, container, false)
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        imagePreviewArea = view.findViewById(R.id.imagePreviewArea)
        imagePreview = view.findViewById(R.id.imagePreview)
        emptyState = view.findViewById(R.id.emptyState)
        enhanceCardContainer = view.findViewById(R.id.enhanceCardContainer)
        checkboxProtect = view.findViewById(R.id.checkboxProtect)
        btnStartEnhancement = view.findViewById(R.id.btnStartEnhancement)
        layoutProgress = view.findViewById(R.id.layoutProgress)
        progressBar = view.findViewById(R.id.progressBar)
        progressStageText = view.findViewById(R.id.progressStageText)
        progressPercentText = view.findViewById(R.id.progressPercentText)
        progressMessageText = view.findViewById(R.id.progressMessageText)
        statusText = view.findViewById(R.id.statusText)
        
        setupEnhanceCards()
        setupClickListeners()
        
        // 체크박스 변경 리스너 추가
        checkboxProtect.setOnCheckedChangeListener { _, _ ->
            // 체크박스 상태 변경 시 버튼 상태 업데이트는 필요 없음 (이미지와 스타일만 확인)
        }
        
        // 초기 버튼 상태 설정
        updateStartButtonState()
    }
    
    private fun setupEnhanceCards() {
        enhanceCardContainer.removeAllViews()
        
        meituStyles.forEach { style ->
            val cardView = LayoutInflater.from(context)
                .inflate(R.layout.item_enhance_card, enhanceCardContainer, false)
            
            val cardTitle = cardView.findViewById<TextView>(R.id.cardTitle)
            val cardThumbnail = cardView.findViewById<ImageView>(R.id.cardThumbnail)
            
            cardTitle.text = style
            
            // 스타일별 썸네일 이미지 설정
            val thumbnailResId = when (style) {
                "모네풍" -> R.drawable.monetsquare1
                "우주" -> R.drawable.spacesquare1
                "눈내리는밤" -> R.drawable.snowsquare1
                "레트로 퓨쳐리즘" -> R.drawable.retrofuturesquare1
                else -> null
            }
            thumbnailResId?.let {
                cardThumbnail.setImageResource(it)
                cardThumbnail.background = null
                // 이미지 라운드 처리
                cardThumbnail.clipToOutline = true
                cardThumbnail.outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(view: android.view.View, outline: android.graphics.Outline) {
                        val cornerRadius = resources.getDimensionPixelSize(R.dimen.card_corner_radius)
                        outline.setRoundRect(0, 0, view.width, view.height, cornerRadius.toFloat())
                    }
                }
            }
            
            cardView.setOnClickListener {
                selectEnhanceStyle(style, cardView)
            }
            
            enhanceCardContainer.addView(cardView)
        }
    }
    
    private fun selectEnhanceStyle(style: String, cardView: View) {
        selectedEnhanceStyle = style
        
        // 모든 카드의 선택 상태 업데이트 (뉴모피즘 스타일 v2)
        for (i in 0 until enhanceCardContainer.childCount) {
            val child = enhanceCardContainer.getChildAt(i)
            if (child == cardView) {
                child.background = context?.getDrawable(R.drawable.card_enhance_neumorphic_selected_v2)
                child.elevation = 10f
                // 카드 플로팅 애니메이션
                val floatAnimation = android.view.animation.AnimationUtils.loadAnimation(
                    requireContext(),
                    R.anim.card_float_up
                )
                child.startAnimation(floatAnimation)
            } else {
                child.background = context?.getDrawable(R.drawable.card_enhance_neumorphic_v2)
                child.elevation = 4f
            }
        }
        
        // 보정 상세 모달 표시
        showEnhanceDetailModal(style)
        
        updateStartButtonState()
    }
    
    private fun showEnhanceDetailModal(style: String) {
        // SharedPreferences에서 "다시 보지 않기" 확인
        val prefs = requireContext().getSharedPreferences("PhotoGuardPrefs", android.content.Context.MODE_PRIVATE)
        val dontShowAgain = prefs.getBoolean("dont_show_enhance_detail_$style", false)
        
        if (dontShowAgain) {
            // 다시 보지 않기로 설정된 경우 모달 표시 안 함
            return
        }
        
        // Bottom Sheet 생성
        val bottomSheetView = layoutInflater.inflate(R.layout.bottom_sheet_enhance_detail, null)
        val bottomSheet = com.google.android.material.bottomsheet.BottomSheetDialog(requireContext())
        bottomSheet.setContentView(bottomSheetView)
        
        // 보정 스타일별 설명 설정
        val enhanceTitle = bottomSheetView.findViewById<TextView>(R.id.enhanceTitle)
        val enhanceDescription = bottomSheetView.findViewById<TextView>(R.id.enhanceDescription)
        val btnSelectEnhance = bottomSheetView.findViewById<Button>(R.id.btnSelectEnhance)
        val btnCancelEnhance = bottomSheetView.findViewById<Button>(R.id.btnCancelEnhance)
        val checkboxDontShowAgain = bottomSheetView.findViewById<android.widget.CheckBox>(R.id.checkboxDontShowAgain)
        
        // 스타일별 설명 설정
        val (title, description) = when (style) {
            "모네풍" -> Pair("모네풍", "인상파 화가 모네의 작품처럼 부드럽고 따뜻한 색감을 적용합니다. 꿈결 같은 분위기를 만들어냅니다.")
            "우주" -> Pair("우주", "깊은 우주 공간과 행성, 별, 성운이 어우러진 신비로운 우주 배경을 연출합니다. 현실적이고 자연스러운 우주 환경의 몽환적인 분위기를 만듭니다.")
            "눈내리는밤" -> Pair("눈내리는밤", "겨울 밤의 신비로운 분위기를 연출합니다. 눈 내리는 효과와 함께 따뜻한 조명으로 로맨틱한 느낌을 줍니다.")
            "레트로 퓨쳐리즘" -> Pair("레트로 퓨쳐리즘", "도시 야경과 네온 간판의 카툰 느낌 배경을 연출합니다. 생생한 전기 색상과 스타일화된 도시 분위기가 특징입니다.")
            else -> Pair(style, "아름다운 보정 효과를 적용합니다.")
        }
        
        enhanceTitle.text = title
        enhanceDescription.text = description
        
        // 스타일별 상세보기 이미지 설정
        val enhancePreview = bottomSheetView.findViewById<ImageView>(R.id.enhancePreview)
        val previewResId = when (style) {
            "모네풍" -> R.drawable.monetexam
            "우주" -> R.drawable.spaceexam
            "눈내리는밤" -> R.drawable.snowexam
            "레트로 퓨쳐리즘" -> R.drawable.retrofutureexam
            else -> null
        }
        previewResId?.let {
            enhancePreview.setImageResource(it)
            enhancePreview.background = null
        }
        
        // 이 보정 선택하기 버튼
        btnSelectEnhance.setOnClickListener {
            bottomSheet.dismiss()
            // 체크박스 상태 저장
            if (checkboxDontShowAgain.isChecked) {
                prefs.edit().putBoolean("dont_show_enhance_detail_$style", true).apply()
            }
        }
        
        // 취소하기 버튼
        btnCancelEnhance.setOnClickListener {
            bottomSheet.dismiss()
        }
        
        bottomSheet.show()
    }
    
    private fun setupClickListeners() {
        imagePreviewArea.setOnClickListener {
            openGallery()
        }
        
        btnStartEnhancement.setOnClickListener {
            if (selectedImageUri != null && selectedEnhanceStyle != null) {
                // 진행률 표시
                layoutProgress.visibility = View.VISIBLE
                layoutProgress.bringToFront() // 다른 뷰 위에 표시되도록
                layoutProgress.alpha = 1f // 즉시 표시
                progressBar.progress = 0
                progressStageText.text = "보정 준비 중..."
                progressPercentText.text = "0%"
                progressMessageText.text = ""
                
                // 보정 시작
                (activity as? MainActivity)?.processMeituEnhancementFromFragment(
                    selectedImageUri!!,
                    selectedEnhanceStyle!!,
                    checkboxProtect.isChecked
                )
            } else {
                Toast.makeText(requireContext(), "이미지와 보정 스타일을 선택해주세요.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun openGallery() {
        // 권한 확인
        val hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_MEDIA_IMAGES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
        
        if (!hasPermission) {
            // 권한 요청
            val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_IMAGES
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            requestPermissions(arrayOf(permission), REQUEST_GALLERY_PERMISSION)
            return
        }
        
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        imagePickerLauncher.launch(intent)
    }
    
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_GALLERY_PERMISSION && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            // 권한 허용 후 갤러리 열기
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            imagePickerLauncher.launch(intent)
        } else {
            Toast.makeText(requireContext(), "갤러리 접근 권한이 필요합니다.", Toast.LENGTH_SHORT).show()
        }
    }
    
    companion object {
        private const val REQUEST_GALLERY_PERMISSION = 200
    }
    
            private fun showImagePreview(uri: Uri) {
                emptyState.visibility = View.GONE
                imagePreview.visibility = View.VISIBLE

                // 이미지 선택 시 네온 테두리 표시
                imagePreviewArea.background = ContextCompat.getDrawable(requireContext(), R.drawable.card_preview_neumorphic_selected)

                // 얼굴 박스 초기화
                imagePreview.clearFaceBoxes()

                Glide.with(this)
                    .load(uri)
                    .into(imagePreview)

                // 얼굴 감지 수행
                detectFacesForPreview(uri)
            }
    
    private fun detectFacesForPreview(uri: Uri) {
        // MainActivity의 얼굴 감지 함수 호출
        (activity as? MainActivity)?.detectFacesForPreview(uri) { faceResponse ->
            // 얼굴 박스 표시
            if (faceResponse != null && faceResponse.numFaces > 0) {
                imagePreview.setFaceBoxes(
                    faceResponse.faceBoxes,
                    faceResponse.imageSize.width,
                    faceResponse.imageSize.height
                )
            }
        }
    }
    
    private fun updateStartButtonState() {
        val isEnabled = selectedImageUri != null && selectedEnhanceStyle != null
        btnStartEnhancement.isEnabled = isEnabled
        // selector가 자동으로 배경색과 텍스트 색상을 처리하므로 enabled 상태만 변경하면 됨
    }
    
    fun showProcessedImage(uri: Uri) {
        showImagePreview(uri)
    }
    
    fun updateProgress(progress: Int, stage: String, message: String) {
        // 프로그레스바가 처음 표시될 때만 애니메이션
        if (layoutProgress.visibility != View.VISIBLE) {
            layoutProgress.visibility = View.VISIBLE
            layoutProgress.alpha = 0f
            layoutProgress.bringToFront() // 다른 뷰 위에 표시되도록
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
    
    fun updateStatus(message: String) {
        statusText.text = message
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
}

