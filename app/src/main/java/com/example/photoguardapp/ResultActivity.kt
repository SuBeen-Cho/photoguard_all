package com.example.photoguardapp

import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide

/**
 * 처리 결과 확인 화면
 * 알림 클릭 시 이 화면으로 이동
 */
class ResultActivity : AppCompatActivity() {
    
    private lateinit var imageView: ImageView
    private lateinit var titleText: TextView
    private lateinit var messageText: TextView
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result)
        
        imageView = findViewById(R.id.resultImageView)
        titleText = findViewById(R.id.resultTitleText)
        messageText = findViewById(R.id.resultMessageText)
        
        val imageUriString = intent.getStringExtra("image_uri")
        val isMeitu = intent.getBooleanExtra("is_meitu", false)
        
        if (imageUriString != null) {
            val imageUri = Uri.parse(imageUriString)
            
            // 이미지 로드
            Glide.with(this)
                .load(imageUri)
                .into(imageView)
            
            // 제목 및 메시지 설정
            if (isMeitu) {
                titleText.text = "Meitu 보정 완료!"
                messageText.text = "보정된 이미지가 갤러리에 저장되었습니다."
            } else {
                titleText.text = "PhotoGuard 보호 완료!"
                messageText.text = "보호된 이미지가 갤러리에 저장되었습니다."
            }
        } else {
            titleText.text = "오류"
            messageText.text = "이미지를 불러올 수 없습니다."
        }
    }
}

