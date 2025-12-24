package com.example.photoguardapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatImageView

/**
 * 얼굴 영역을 표시하는 커스텀 ImageView
 */
class FaceDetectionImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {

    private var faceBoxes: List<FaceBox> = emptyList()
    private var imageWidth: Int = 0
    private var imageHeight: Int = 0
    
    private val faceBoxPaint = Paint().apply {
        color = 0xFFFF0000.toInt() // 빨간색
        style = Paint.Style.STROKE
        strokeWidth = 4f
        isAntiAlias = true
    }
    
    private val faceBoxTextPaint = Paint().apply {
        color = 0xFFFF0000.toInt() // 빨간색
        textSize = 24f
        isAntiAlias = true
        textAlign = Paint.Align.LEFT
    }

    /**
     * 얼굴 박스 정보 설정
     */
    fun setFaceBoxes(boxes: List<FaceBox>, originalImageWidth: Int, originalImageHeight: Int) {
        this.faceBoxes = boxes
        this.imageWidth = originalImageWidth
        this.imageHeight = originalImageHeight
        invalidate() // 뷰 다시 그리기
    }

    /**
     * 얼굴 박스 초기화
     */
    fun clearFaceBoxes() {
        this.faceBoxes = emptyList()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        if (faceBoxes.isEmpty() || imageWidth == 0 || imageHeight == 0) {
            return
        }
        
        // ImageView의 실제 표시 영역 계산
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        
        // 이미지의 실제 표시 크기 계산 (scaleType에 따라 다름)
        val scaleType = scaleType
        val drawable = drawable ?: return
        
        val drawableWidth = drawable.intrinsicWidth.toFloat()
        val drawableHeight = drawable.intrinsicHeight.toFloat()
        
        // 이미지 스케일 계산
        val scaleX = viewWidth / imageWidth
        val scaleY = viewHeight / imageHeight
        
        // centerCrop의 경우 더 큰 스케일 사용
        val scale = if (scaleType == ScaleType.CENTER_CROP) {
            maxOf(scaleX, scaleY)
        } else {
            minOf(scaleX, scaleY)
        }
        
        // 이미지가 중앙에 배치되는 경우 오프셋 계산
        val scaledWidth = imageWidth * scale
        val scaledHeight = imageHeight * scale
        val offsetX = (viewWidth - scaledWidth) / 2f
        val offsetY = (viewHeight - scaledHeight) / 2f
        
        // 얼굴 박스 그리기
        faceBoxes.forEachIndexed { index, box ->
            val left = offsetX + box.x * scale
            val top = offsetY + box.y * scale
            val right = offsetX + (box.x + box.width) * scale
            val bottom = offsetY + (box.y + box.height) * scale
            
            // 박스 그리기
            canvas.drawRect(left, top, right, bottom, faceBoxPaint)
            
            // 얼굴 번호 표시
            val text = "얼굴 ${index + 1}"
            val textY = top - 10f
            canvas.drawText(text, left, textY, faceBoxTextPaint)
        }
    }
}

