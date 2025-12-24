package com.example.photoguardapp.views

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.content.ContextCompat
import com.example.photoguardapp.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 커스텀 별 모양 버튼 with 경로 애니메이션
 */
class AnimatedStarButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val starPath = Path()
    private val animatedPath = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.light_yellow_cream)
    }
    
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = ContextCompat.getColor(context, R.color.cream_neon)
        setShadowLayer(12f, 0f, 0f, Color.argb(100, 236, 239, 202))
    }
    
    private var animationProgress = 0f
    private var isPressed = false
    
    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null) // 그림자 효과를 위해 필요
        createStarPath()
    }
    
    private fun createStarPath() {
        val centerX = width / 2f
        val centerY = height / 2f
        val radius = (width.coerceAtMost(height) / 2f) * 0.7f
        
        starPath.reset()
        val points = 5
        val angleStep = (2 * PI) / points
        
        for (i in 0 until points * 2) {
            val angle = (i * angleStep / 2 - PI / 2).toFloat()
            val r = if (i % 2 == 0) radius else radius * 0.4f
            val x = centerX + (r * cos(angle))
            val y = centerY + (r * sin(angle))
            
            if (i == 0) {
                starPath.moveTo(x, y)
            } else {
                starPath.lineTo(x, y)
            }
        }
        starPath.close()
    }
    
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        createStarPath()
    }
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        if (starPath.isEmpty) return
        
        // 경로 애니메이션 적용
        val pathMeasure = PathMeasure(starPath, false)
        val pathLength = pathMeasure.length
        
        animatedPath.reset()
        val distance = pathLength * animationProgress
        
        if (distance > 0) {
            val segmentPath = Path()
            pathMeasure.getSegment(0f, distance, segmentPath, true)
            animatedPath.addPath(segmentPath)
        }
        
        // 글로우 효과 (눌림 상태일 때)
        if (isPressed) {
            canvas.drawPath(animatedPath, glowPaint)
        }
        
        // 별 그리기
        canvas.drawPath(animatedPath, paint)
    }
    
    /**
     * 별 경로 애니메이션 시작
     */
    fun animateStar(duration: Long = 800) {
        val animator = ObjectAnimator.ofFloat(this, "animationProgress", 0f, 1f).apply {
            this.duration = duration
            interpolator = AccelerateDecelerateInterpolator()
        }
        animator.start()
    }
    
    /**
     * 눌림 애니메이션
     */
    fun animatePress() {
        isPressed = true
        
        val scaleX = ObjectAnimator.ofFloat(this, "scaleX", 1f, 0.9f, 1f)
        val scaleY = ObjectAnimator.ofFloat(this, "scaleY", 1f, 0.9f, 1f)
        val alpha = ObjectAnimator.ofFloat(this, "alpha", 1f, 0.7f, 1f)
        
        val animatorSet = AnimatorSet().apply {
            playTogether(scaleX, scaleY, alpha)
            duration = 200
            interpolator = AccelerateDecelerateInterpolator()
            addListener(object : Animator.AnimatorListener {
                override fun onAnimationEnd(animation: Animator) {
                    isPressed = false
                    invalidate()
                }
                override fun onAnimationStart(animation: Animator) {}
                override fun onAnimationCancel(animation: Animator) {}
                override fun onAnimationRepeat(animation: Animator) {}
            })
        }
        animatorSet.start()
        invalidate()
    }
    
    /**
     * 애니메이션 진행도 설정 (ObjectAnimator용)
     */
    fun setAnimationProgress(progress: Float) {
        animationProgress = progress
        invalidate()
    }
    
    fun getAnimationProgress(): Float = animationProgress
}

