package com.example.photoguardapp

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class SplashActivity : AppCompatActivity() {
    
    private lateinit var btnStart: Button
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 시스템 바를 배경으로 덮기 (상태바, 네비게이션 바)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        
        // 네비게이션 바만 숨기기 (상태바는 보이게)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController?.hide(WindowInsetsCompat.Type.navigationBars())
        windowInsetsController?.systemBarsBehavior = 
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        
        setContentView(R.layout.activity_splash)
        
        btnStart = findViewById(R.id.btnStart)
        
        btnStart.setOnClickListener {
            // 항상 튜토리얼 화면으로 이동 (새로 접속할 때마다 표시)
            startActivity(Intent(this, TutorialActivity::class.java))
            finish()
        }
    }
}

