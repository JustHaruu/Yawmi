package com.example.yawmi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {

        // ЭТА СТРОКА ВЫВЕДЕТ СООБЩЕНИЕ В ЛОГИ, КОГДА БУДИЛЬНИК СРАБОТАЕТ
        android.util.Log.d("YawmiTest", "БУДИЛЬНИК СРАБОТАЛ!")

        // Получаем текст события, который мы передали из будильника
        val title = intent.getStringExtra("EVENT_TITLE") ?: "Напоминание"

        // Вызываем нашу функцию уведомления
        showNotification(
            context = context,
            title = "Ями напоминает:",
            message = title
        )
    }
}