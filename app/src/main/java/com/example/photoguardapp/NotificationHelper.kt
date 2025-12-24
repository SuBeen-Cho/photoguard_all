package com.example.photoguardapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * 알림 관리 유틸리티 클래스
 */
object NotificationHelper {
    const val CHANNEL_ID = "photoguard_processing_channel"
    private const val CHANNEL_NAME = "PhotoGuard 처리"
    private const val NOTIFICATION_ID_PROCESSING = 1001
    private const val NOTIFICATION_ID_COMPLETE = 1002
    
    /**
     * 알림 채널 생성 (Android 8.0+)
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "PhotoGuard 이미지 처리 진행 상황"
                setShowBadge(false)
            }
            
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    /**
     * 처리 중 알림 표시
     */
    fun showProcessingNotification(
        context: Context,
        progress: Int = 0,
        message: String = "PhotoGuard 처리 중..."
    ) {
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("PhotoGuard 처리 중...")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_menu_upload)
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOnlyAlertOnce(true)
            .build()
        
        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.notify(NOTIFICATION_ID_PROCESSING, notification)
    }
    
    /**
     * 완료 알림 표시
     */
    fun showCompleteNotification(
        context: Context,
        imageUri: String?,
        isMeitu: Boolean = false
    ) {
        // 처리 중 알림 제거
        cancelProcessingNotification(context)
        
        // 결과 확인 화면으로 이동하는 Intent
        val intent = Intent(context, ResultActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("image_uri", imageUri)
            putExtra("is_meitu", isMeitu)
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val title = if (isMeitu) "Meitu 보정 완료!" else "PhotoGuard 보호 완료!"
        val text = if (isMeitu) "보정된 이미지를 확인하세요" else "보호된 이미지를 확인하세요"
        
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
        
        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.notify(NOTIFICATION_ID_COMPLETE, notification)
    }
    
    /**
     * 오류 알림 표시
     */
    fun showErrorNotification(context: Context, errorMessage: String) {
        cancelProcessingNotification(context)
        
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("처리 실패")
            .setContentText(errorMessage)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        
        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.notify(NOTIFICATION_ID_COMPLETE + 1, notification)
    }
    
    /**
     * 처리 중 알림 취소
     */
    fun cancelProcessingNotification(context: Context) {
        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.cancel(NOTIFICATION_ID_PROCESSING)
    }
    
    /**
     * 모든 알림 취소
     */
    fun cancelAllNotifications(context: Context) {
        val notificationManager = NotificationManagerCompat.from(context)
        notificationManager.cancelAll()
    }
}

