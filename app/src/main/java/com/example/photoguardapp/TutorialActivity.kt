package com.example.photoguardapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.viewpager2.widget.ViewPager2

class TutorialActivity : AppCompatActivity() {
    
    private lateinit var viewPager: ViewPager2
    private lateinit var btnNext: Button
    private lateinit var btnSkip: TextView
    private lateinit var indicatorLayout: LinearLayout
    
    private val tutorialPages = listOf(
        TutorialPage(
            title = "쉽고 빠른 안전 촬영",
            description = "PhotoGuard 카메라로 촬영하면 자동으로 AI 보호 기능이 적용됩니다. 복잡한 설정 없이 한 번의 촬영으로 안전하게 보호하세요.",
            illustrationRes = R.drawable.tuto1
        ),
        TutorialPage(
            title = "AI 보정의 아름다움",
            description = "4가지 아름다운 필터 스타일을 통해 사진을 더욱 아름답게 만들 수 있습니다. 또한 PhotoGuard도 동시에 적용할 수 있습니다.",
            illustrationRes = R.drawable.tuto2
        ),
        TutorialPage(
            title = "자동 저장과 갤러리 연동",
            description = "보호된 사진은 자동으로 갤러리에 저장됩니다. 원본은 안전하게 삭제되어 저장 공간도 절약할 수 있어요.",
            illustrationRes = R.drawable.tuto3
        )
    )
    
    data class TutorialPage(
        val title: String,
        val description: String,
        val illustrationRes: Int
    )
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tutorial)
        
        viewPager = findViewById(R.id.viewPager)
        btnNext = findViewById(R.id.btnNext)
        btnSkip = findViewById(R.id.btnSkip)
        indicatorLayout = findViewById(R.id.indicatorLayout)
        
        // ViewPager2 어댑터 설정
        viewPager.adapter = TutorialPagerAdapter(tutorialPages)
        
        // 인디케이터 생성
        createIndicators()
        
        // 현재 페이지에 따라 버튼 텍스트 변경
        updateButtonText()
        
        // ViewPager 페이지 변경 리스너
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                updateButtonText()
                updateIndicators(position)
            }
        })
        
        // 다음 버튼 클릭
        btnNext.setOnClickListener {
            val currentItem = viewPager.currentItem
            if (currentItem < tutorialPages.size - 1) {
                viewPager.setCurrentItem(currentItem + 1, true)
            } else {
                // 마지막 페이지에서 시작하기
                finishTutorial()
            }
        }
        
        // 건너뛰기 버튼 클릭
        btnSkip.setOnClickListener {
            finishTutorial()
        }
    }
    
    private fun createIndicators() {
        indicatorLayout.removeAllViews()
        for (i in tutorialPages.indices) {
            val indicator = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    resources.getDimensionPixelSize(R.dimen.margin_small),
                    resources.getDimensionPixelSize(R.dimen.margin_small)
                ).apply {
                    if (i < tutorialPages.size - 1) {
                        marginEnd = resources.getDimensionPixelSize(R.dimen.margin_small)
                    }
                }
                background = ContextCompat.getDrawable(this@TutorialActivity, R.drawable.indicator_inactive)
            }
            indicatorLayout.addView(indicator)
        }
        updateIndicators(0)
    }
    
    private fun updateIndicators(position: Int) {
        for (i in 0 until indicatorLayout.childCount) {
            val indicator = indicatorLayout.getChildAt(i)
            if (i == position) {
                indicator.background = ContextCompat.getDrawable(this@TutorialActivity, R.drawable.indicator_active)
                indicator.alpha = 1.0f
            } else {
                indicator.background = ContextCompat.getDrawable(this@TutorialActivity, R.drawable.indicator_inactive)
                indicator.alpha = 0.5f
            }
        }
    }
    
    private fun updateButtonText() {
        val currentItem = viewPager.currentItem
        if (currentItem == tutorialPages.size - 1) {
            btnNext.text = "시작하기"
        } else {
            btnNext.text = "다음"
        }
    }
    
    private fun finishTutorial() {
        // 튜토리얼 완료 표시는 저장하지 않음 (매번 표시하기 위해)
        // sharedPreferences.edit().putBoolean("has_seen_tutorial", true).apply()
        
        // 메인 화면으로 이동
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}

