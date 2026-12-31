package com.arashiaz.arivoice

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.util.Calendar

/** Commands that use public Android intents and APIs only; no screen reading. */
object DeviceActions {
    data class Result(val ok: Boolean, val message: String, val english: String = message)

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }

    fun setAlarm(context: Context, hour: Int, minute: Int): Result {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour)
            .putExtra(AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "آری‌ویس")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        val time = "%02d:%02d".format(hour, minute)
        return if (start(context, intent)) Result(true, "هشدار برای ساعت $time تنظیم شد", "Alarm set for $time")
        else Result(false, "برنامهٔ ساعتی که هشدار را بپذیرد پیدا نشد")
    }

    fun setTimer(context: Context, seconds: Int): Result {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "آری‌ویس")
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        return if (start(context, intent)) Result(true, "تایمر ${spokenDuration(seconds)} شروع شد", "Timer started")
        else Result(false, "برنامهٔ ساعتی که تایمر را بپذیرد پیدا نشد")
    }

    fun spokenDuration(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return listOfNotNull(
            h.takeIf { it > 0 }?.let { "$it ساعت" },
            m.takeIf { it > 0 }?.let { "$it دقیقه" },
            s.takeIf { it > 0 }?.let { "$it ثانیه" }
        ).joinToString(" و ")
    }

    fun flashlight(context: Context, on: Boolean): Result {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result(false, "این گوشی چراغ‌قوه ندارد")
            manager.setTorchMode(id, on)
            if (on) Result(true, "چراغ‌قوه روشن شد", "Flashlight on") else Result(true, "چراغ‌قوه خاموش شد", "Flashlight off")
        } catch (e: Exception) {
            Result(false, "چراغ‌قوه در دسترس نیست؛ شاید دوربین در حال استفاده است")
        }
    }

    fun volume(context: Context, action: VolumeAction): Result {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return try {
            val direction = when (action) {
                VolumeAction.UP -> AudioManager.ADJUST_RAISE
                VolumeAction.DOWN -> AudioManager.ADJUST_LOWER
                VolumeAction.MUTE -> AudioManager.ADJUST_MUTE
                VolumeAction.UNMUTE -> AudioManager.ADJUST_UNMUTE
            }
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            when (action) {
                VolumeAction.UP -> Result(true, "صدا بلندتر شد", "Volume up")
                VolumeAction.DOWN -> Result(true, "صدا کمتر شد", "Volume down")
                VolumeAction.MUTE -> Result(true, "صدای رسانه قطع شد", "Muted")
                VolumeAction.UNMUTE -> Result(true, "صدای رسانه وصل شد", "Unmuted")
            }
        } catch (_: SecurityException) {
            Result(false, "تغییر صدا در حالت «مزاحم نشوید» مجاز نیست")
        }
    }

    fun settingsPanel(context: Context, panel: PanelKind): Result {
        val q = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val action = when (panel) {
            PanelKind.WIFI -> if (q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
            PanelKind.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            PanelKind.INTERNET -> if (q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS
            PanelKind.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            PanelKind.LOCATION -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            PanelKind.SOUND -> if (q) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
        }
        return if (start(context, Intent(action))) Result(true, "تنظیمات باز شد؛ روشن یا خاموش کردن با خودتان است", "Settings opened")
        else Result(false, "این تنظیمات روی گوشی شما باز نشد")
    }

    fun takePhoto(context: Context): Result =
        if (start(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) Result(true, "دوربین باز شد", "Camera opened")
        else Result(false, "برنامهٔ دوربین پیدا نشد")

    fun tellTime(calendar: Calendar = Calendar.getInstance()): Result {
        val time = "%d:%02d".format(calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
        return Result(true, "ساعت $time است", "It's $time")
    }

    fun tellDate(): Result = Result(true, JalaliDate.spokenToday())

    fun battery(context: Context): Result {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (level !in 0..100) return Result(false, "میزان شارژ خوانده نشد")
        val charging = manager.isCharging
        return Result(true, "شارژ باتری $level درصد است${if (charging) " و در حال شارژ است" else ""}",
            "Battery is at $level percent")
    }

    /** Opens the dialer with the number filled; the call starts directly only when allowed. */
    fun call(context: Context, number: String, direct: Boolean): Result {
        val uri = Uri.fromParts("tel", number, null)
        if (direct && start(context, Intent(Intent.ACTION_CALL, uri))) return Result(true, "در حال تماس…", "Calling")
        return if (start(context, Intent(Intent.ACTION_DIAL, uri))) Result(true, "شماره آماده است؛ دکمهٔ تماس را بزنید", "Number ready")
        else Result(false, "برنامهٔ تلفن پیدا نشد")
    }

    /** SMS opens the messaging app with text filled in; the user presses send. */
    fun sms(context: Context, number: String, body: String): Result {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))
            .putExtra("sms_body", body)
        return if (start(context, intent)) Result(true, "پیامک آماده است؛ برای ارسال دکمهٔ فرستادن را بزنید", "Message ready")
        else Result(false, "برنامهٔ پیامک پیدا نشد")
    }
}
