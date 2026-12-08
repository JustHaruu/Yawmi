package com.example.yawmi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.yawmi.ui.theme.YawmiTheme

import android.provider.Settings
import android.net.Uri

import androidx.compose.ui.Alignment
import java.util.Locale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete

import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.LaunchedEffect

import java.util.Date
import androidx.core.content.edit

import android.os.Build
import android.app.AlarmManager
import android.content.Intent
import androidx.core.net.toUri

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel()

        setContent {
            YawmiTheme {
                // Вызываем наш главный экран
                MainScreen()
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Напоминания Ями"
            val descriptionText = "Уведомления о событиях"
            val importance = android.app.NotificationManager.IMPORTANCE_HIGH
            val channel = android.app.NotificationChannel("yawmi_channel", name, importance).apply {
                description = descriptionText
            }
            val notificationManager: android.app.NotificationManager =
                getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("yawmi_prefs", Context.MODE_PRIVATE) }
    val gson = remember { Gson() }

    // Запрос разрешения на уведомления (Android 13+)
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            android.widget.Toast.makeText(context, "Без разрешения уведомления не придут!", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    // Запускаем запрос при старте экрана
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }


    // Загружаем сохраненные события при запуске
    val eventList = remember { mutableStateListOf<EventItem>() }

    LaunchedEffect(Unit) {
        val json = prefs.getString("events_list", null)
        if (json != null) {
            val type = object : TypeToken<MutableList<EventItem>>() {}.type
            val savedList = gson.fromJson<MutableList<EventItem>>(json, type)
            if (savedList != null) {
                eventList.addAll(savedList)
                // Восстанавливаем будильники для всех событий при запуске
                savedList.forEach { event ->
                    scheduleAlarm(context, event)
                }
            }
        }
    }

    // Функция для сохранения списка в память телефона
    fun saveEvents() {
        val json = gson.toJson(eventList)
        prefs.edit { putString("events_list", json) }
    }

    var eventTitle by remember { mutableStateOf("") }

    // selectedTime хранит и дату, и время
    var selectedTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var showTimePicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Yaw-Mi",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Текстовое поле
        OutlinedTextField(
            value = eventTitle,
            onValueChange = { eventTitle = it },
            label = { Text("Название события") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Кнопки выбора ДАТЫ и ВРЕМЕНИ в ряд
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Кнопка даты
            Button(
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
            ) {
                val dateText = java.text.SimpleDateFormat("dd.MM", java.util.Locale.getDefault()).format(Date(selectedTime))
                Text(dateText)
            }

            // Кнопка времени
            Button(
                onClick = { showTimePicker = true },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                val timeText = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(Date(selectedTime))
                Text(timeText)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                if (eventTitle.isNotBlank() && selectedTime > System.currentTimeMillis()) {
                    // ...
                } else if (eventTitle.isNotBlank() && selectedTime <= System.currentTimeMillis()) {
                    android.widget.Toast.makeText(context, "Нельзя добавить событие в прошлом!", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Добавить событие")
        }

        // Тестовая кнопка
        Button(
            onClick = {
                // Вызываем наше уведомление
                showNotification(
                    context = context,
                    title = "Ями тест",
                    message = "Это тестовое уведомление! Работает."
                )
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Text("Проверить уведомление")
        }
        Spacer(modifier = Modifier.height(16.dp))

        Spacer(modifier = Modifier.height(16.dp))


        // Список
        LazyColumn(
            modifier = Modifier.weight(1f) // Добавляем weight, чтобы список занимал оставшееся место и не выталкивал кнопки
        ) {
            items(
                items = eventList,
                key = { it.id } // <--- ВОТ ЭТО ГЛАВНОЕ! Говорим Compose отслеживать уникальный ID каждого элемента
            ) { event ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, // Раздвигаем текст и кнопку по краям
                        verticalAlignment = Alignment.CenterVertically // Выравниваем по центру по высоте
                    ) {
                        Column(modifier = Modifier.weight(1f)) { // weight(1f) заставляет текст занимать всё свободное место
                            Text(text = event.title, style = MaterialTheme.typography.bodyLarge)
                            val dateTimeText = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(event.timeInMillis))
                            Text(
                                text = dateTimeText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Кнопка удаления (иконка корзины)
                        IconButton(
                            onClick = {
                                // 1. Отменяем будильник в системе!
                                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
                                val intent = android.content.Intent(context, ReminderReceiver::class.java)
                                val pendingIntent = android.app.PendingIntent.getBroadcast(
                                    context,
                                    event.id,
                                    intent,
                                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                                )
                                alarmManager.cancel(pendingIntent) // Отменяем будильник

                                // 2. Удаляем из списка и сохраняем
                                eventList.remove(event)
                                saveEvents()
                            }
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Delete,
                                contentDescription = "Удалить",
                                tint = MaterialTheme.colorScheme.error // Красный цвет
                            )
                        }
                    }
                }
            }
        }

        // Кнопка очистки прошедших событий
        if (eventList.isNotEmpty()) { // Показываем кнопку только если есть события
            TextButton(
                onClick = {
                    // Оставляем только те события, время которых еще не наступило
                    val futureEvents = eventList.filter { it.timeInMillis > System.currentTimeMillis() }

                    // Отменяем будильники для прошедших
                    val pastEvents = eventList.filter { it.timeInMillis <= System.currentTimeMillis() }
                    pastEvents.forEach { event ->
                        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
                        val intent = android.content.Intent(context, ReminderReceiver::class.java)
                        val pendingIntent = android.app.PendingIntent.getBroadcast(
                            context, event.id, intent,
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                        )
                        alarmManager.cancel(pendingIntent)
                    }

                    // Обновляем список
                    eventList.clear()
                    eventList.addAll(futureEvents)
                    saveEvents()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Очистить прошедшие")
            }
        }

        // --- ДИАЛОГИ ---

        // Выбор времени
        if (showTimePicker) {
            val timePickerState = rememberTimePickerState(is24Hour = true)
            AlertDialog(
                onDismissRequest = { showTimePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        val calendar = java.util.Calendar.getInstance()
                        calendar.timeInMillis = selectedTime
                        calendar.set(java.util.Calendar.HOUR_OF_DAY, timePickerState.hour)
                        calendar.set(java.util.Calendar.MINUTE, timePickerState.minute)
                        selectedTime = calendar.timeInMillis
                        showTimePicker = false
                    }) { Text("ОК") }
                },
                dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Отмена") } },
                text = { TimePicker(state = timePickerState) }
            )
        }

        // Выбор даты
        if (showDatePicker) {
            val datePickerDialog = android.app.DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    val calendar = java.util.Calendar.getInstance()
                    calendar.timeInMillis = selectedTime
                    calendar.set(java.util.Calendar.YEAR, year)
                    calendar.set(java.util.Calendar.MONTH, month)
                    calendar.set(java.util.Calendar.DAY_OF_MONTH, dayOfMonth)
                    selectedTime = calendar.timeInMillis
                    showDatePicker = false
                },
                java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
                java.util.Calendar.getInstance().get(java.util.Calendar.MONTH),
                java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
            )
            LaunchedEffect(showDatePicker) {
                datePickerDialog.show()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    YawmiTheme {
        MainScreen()
    }
}

// Модель одного события
data class EventItem(
    val id: Int,
    val title: String,
    val timeInMillis: Long // Время события в миллисекундах (стандарт для Android)
)

fun showNotification(context: Context, title: String, message: String) {
    // Создаем Intent, чтобы при клике на уведомление открывалось приложение
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
    val pendingIntent = android.app.PendingIntent.getActivity(
        context, 0, intent, android.app.PendingIntent.FLAG_IMMUTABLE
    )

    // Строим уведомление
    val builder = androidx.core.app.NotificationCompat.Builder(context, "yawmi_channel")
        .setSmallIcon(android.R.drawable.ic_dialog_info) // Используем стандартную иконку
        .setContentTitle(title)
        .setContentText(message)
        .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true) // Уведомление исчезнет при нажатии
        .setDefaults(androidx.core.app.NotificationCompat.DEFAULT_ALL) // звук

    // Показываем
    val notificationManager = androidx.core.app.NotificationManagerCompat.from(context)
    // Проверка разрешения (для Android 13+)
    if (androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    ) {
        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }
}

fun scheduleAlarm(context: Context, event: EventItem) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    // Intent, который сработает в нужное время
    val intent = Intent(context, ReminderReceiver::class.java).apply {
        putExtra("EVENT_TITLE", event.title)
    }

    // Уникальный код запроса, чтобы будильники не перезаписывали друг друга (берем ID события)
    val pendingIntent = android.app.PendingIntent.getBroadcast(
        context,
        event.id,
        intent,
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
    )

    // Устанавливаем точный будильник
    // ВАЖНО: Если время уже прошло, мы не ставим будильник в прошлое
    if (event.timeInMillis > System.currentTimeMillis()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, event.timeInMillis, pendingIntent
                )
            } else {
                // Если разрешения нет — ведем пользователя в настройки
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = "package:${context.packageName}".toUri()
                }
                context.startActivity(intent)

                // И на всякий случай ставим неточный будильник, чтобы хоть что-то сработало
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP, event.timeInMillis, pendingIntent
                )
            }
        }
    }
}