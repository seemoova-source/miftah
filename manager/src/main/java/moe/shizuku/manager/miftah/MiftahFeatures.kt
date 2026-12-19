package moe.shizuku.manager.miftah

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import moe.shizuku.manager.MainActivity
import moe.shizuku.manager.receiver.BootCompleteReceiver

class Feature(
    val id: String,
    val title: String,
    val desc: String,
    val badge: String,
    val type: Int,
    val isOn: (() -> Boolean)? = null,
    val setOn: ((Boolean) -> Unit)? = null,
    val run: (() -> String)? = null,
    val hint: String = "",
    val runWith: ((String) -> String)? = null,
    val presets: List<Pair<String, String>> = emptyList()
)

object MiftahFeatures {

    const val TOGGLE = 0
    const val ACTION = 1
    const val INFO = 2
    const val INPUT = 3
    const val PRESETS = 4

    fun prefs(ctx: Context) = ctx.getSharedPreferences("miftah", Context.MODE_PRIVATE)

    private fun watchdogAlarm(ctx: Context, on: Boolean) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            ctx, 77, Intent(ctx, MiftahWatchdogReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        if (on) {
            am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + 120000, 15 * 60 * 1000, pi)
        } else {
            am.cancel(pi)
        }
    }

    fun all(ctx: Context): List<Feature> = listOf(

        Feature("watchdog", "حرس المِفتاح", "يفحص الخدمة كل ربع ساعة وينبّهك لو وقعت", "بدون", TOGGLE,
            isOn = { prefs(ctx).getBoolean("watchdog", false) },
            setOn = { on -> prefs(ctx).edit().putBoolean("watchdog", on).apply(); watchdogAlarm(ctx, on) }),

        Feature("watchdog_sound", "منبّه الانقطاع", "يصوّت مع التنبيه بدل ما يبقى صامت", "إشعارات", TOGGLE,
            isOn = { prefs(ctx).getBoolean("watchdog_sound", false) },
            setOn = { on -> prefs(ctx).edit().putBoolean("watchdog_sound", on).apply() }),

        Feature("boot", "تفعيل عند الإقلاع", "يفعّل الخدمة أول ما الموبايل يقوم", "بدون", TOGGLE,
            isOn = {
                ctx.packageManager.getComponentEnabledSetting(
                    ComponentName(ctx, BootCompleteReceiver::class.java)
                ) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            setOn = { on ->
                ctx.packageManager.setComponentEnabledSetting(
                    ComponentName(ctx, BootCompleteReceiver::class.java),
                    if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }),

        Feature("battery_mode", "وضع البطارية", "يوقف الحرس لو البطارية أقل من ١٥٪", "بدون", TOGGLE,
            isOn = { prefs(ctx).getBoolean("battery_mode", true) },
            setOn = { on -> prefs(ctx).edit().putBoolean("battery_mode", on).apply() }),

        Feature("devoptions", "تفعيل باللمسة", "يفتح إعدادات المطوّرين على طول", "بدون", ACTION,
            run = {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                "اتفتحت إعدادات المطوّرين"
            }),

        Feature("health", "تقرير الصحة", "يفحص الخدمة والصلاحيات ويقول لك الناقص", "بدون", INFO,
            run = {
                val script = """
                    echo "الخدمة: ${'$'}(id -u) / ${'$'}(id -un)"
                    echo "الإصدار: ${'$'}(getprop ro.build.version.release) SDK ${'$'}(getprop ro.build.version.sdk)"
                    echo "التصحيح: ${'$'}(settings get global adb_enabled)"
                    echo "الشاشة: ${'$'}(wm size | tr '\n' ' ')"
                    echo "الحزمة: ${'$'}(pm path com.seemoova.miftah >/dev/null && echo موجودة)"
                """.trimIndent()
                MiftahShell.text(script)
            }),

        Feature("grant", "منح صلاحية", "امنح أي صلاحية لأي تطبيق فورًا", "بدون", INPUT,
            hint = "اسم الحزمة ثم الصلاحية، مثال: com.app android.permission.CAMERA",
            runWith = { s ->
                val p = s.trim().split(" ", limit = 2)
                if (p.size < 2) "اكتب اسم الحزمة والصلاحية"
                else MiftahShell.run("pm grant ${p[0]} ${p[1]}").let { if (it.exit == 0) "تم المنح" else it.out }
            }),

        Feature("revoke_all", "سحب كل الصلاحيات", "يلغي صلاحيات تطبيق كلها مرة واحدة", "بدون", INPUT,
            hint = "اسم الحزمة",
            runWith = { pkg ->
                val s = pkg.trim()
                if (s.isEmpty()) "اكتب اسم الحزمة"
                else MiftahShell.run(
                    "for p in ${'$'}(dumpsys package ${s} | grep -o 'android.permission.[A-Z_]*' | sort -u); do pm revoke ${s} ${'$'}p 2>/dev/null; done; echo خلص"
                ).out
            }),

        Feature("wss", "منح إعدادات النظام", "يمنح WRITE_SECURE_SETTINGS لتطبيق", "بدون", INPUT,
            hint = "اسم الحزمة",
            runWith = { pkg ->
                val s = pkg.trim()
                if (s.isEmpty()) "اكتب اسم الحزمة"
                else MiftahShell.run("pm grant ${s} android.permission.WRITE_SECURE_SETTINGS").let {
                    if (it.exit == 0) "تم المنح" else it.out
                }
            }),

        Feature("appops", "صلاحيات الأوبس", "يتحكم في الصلاحيات المخفية للتطبيقات", "بدون", INPUT,
            hint = "الحزمة ثم العملية ثم allow أو deny، مثال: com.app CAMERA deny",
            runWith = { s ->
                val p = s.trim().split(" ")
                if (p.size < 3) "اكتب: الحزمة العملية allow/deny"
                else MiftahShell.run("appops set ${p[0]} ${p[1]} ${p[2]}").let {
                    if (it.exit == 0) "تم" else it.out
                }
            }),

        Feature("freeze", "تجميد تطبيق", "يوقف التطبيق من غير ما تحذفه", "بدون", INPUT,
            hint = "اسم الحزمة",
            runWith = { pkg ->
                val s = pkg.trim()
                if (s.isEmpty()) "اكتب اسم الحزمة"
                else MiftahShell.run("pm disable-user --user 0 ${s}").out
            }),

        Feature("unfreeze", "فك التجميد", "يرجّع التطبيق المجمّد يشتغل", "بدون", INPUT,
            hint = "اسم الحزمة",
            runWith = { pkg ->
                val s = pkg.trim()
                if (s.isEmpty()) "اكتب اسم الحزمة"
                else MiftahShell.run("pm enable ${s}").out
            }),

        Feature("clear", "مسح بيانات تطبيق", "يمسح بيانات التطبيق وكأنه جديد", "بدون", INPUT,
            hint = "اسم الحزمة — البيانات بتتمسح نهائيًا",
            runWith = { pkg ->
                val s = pkg.trim()
                if (s.isEmpty()) "اكتب اسم الحزمة"
                else MiftahShell.run("pm clear ${s}").out
            }),

        Feature("extract", "استخراج APK", "يحفظ نسخة APK في مجلد التنزيلات", "تخزين", INPUT,
            hint = "اسم الحزمة",
            runWith = { pkg ->
                val s = pkg.trim()
                if (s.isEmpty()) "اكتب اسم الحزمة"
                else {
                    val path = MiftahShell.text("pm path ${s}").replace("package:", "").trim().lines().firstOrNull() ?: ""
                    if (path.isEmpty()) "مفيش تطبيق بالاسم ده"
                    else MiftahShell.run("cp ${path} /sdcard/Download/${s}.apk && echo اتحفظ في التنزيلات").out
                }
            }),

        Feature("apps", "قائمة تطبيقاتك", "يعرض كل التطبيقات اللي انت مثبتها", "بدون", INFO,
            run = { MiftahShell.text("pm list packages -3 | sed 's/package://' | sort | head -60") }),

        Feature("anim_off", "إلغاء الأنيميشن", "يلغي حركات النوافذ ويسرّع الواجهة", "آمنة", TOGGLE,
            isOn = { MiftahShell.text("settings get global window_animation_scale").trim() in listOf("0", "0.0") },
            setOn = { on ->
                val v = if (on) "0" else "1"
                MiftahShell.run("settings put global window_animation_scale ${v}")
            }),

        Feature("trans_off", "إلغاء حركات الانتقال", "يلغي حركات الانتقال بين الشاشات", "آمنة", TOGGLE,
            isOn = { MiftahShell.text("settings get global transition_animation_scale").trim() in listOf("0", "0.0") },
            setOn = { on ->
                val v = if (on) "0" else "1"
                MiftahShell.run("settings put global transition_animation_scale ${v}")
            }),

        Feature("doze", "وضع النوم العميق", "يدخل الجهاز في نوم عميق فورًا", "بدون", ACTION,
            run = { MiftahShell.run("dumpsys deviceidle force-idle").let { if (it.exit == 0) "دخل النوم العميق" else it.out } }),

        Feature("ram", "تنظيف الرام", "يقفل تطبيقات الخلفية الزايدة", "بدون", ACTION,
            run = { MiftahShell.run("am kill-all").let { if (it.exit == 0) "اتقفلت تطبيقات الخلفية" else it.out } }),

        Feature("battery_reset", "معايرة البطارية", "يصفّر سجل استهلاك البطارية", "بدون", ACTION,
            run = { MiftahShell.run("dumpsys batterystats --reset").let { if (it.exit == 0) "اتصفّر السجل" else it.out } }),

        Feature("device_health", "صحة الجهاز", "حرارة ورام ومساحة وبطارية في تقرير", "بدون", INFO,
            run = {
                MiftahShell.text(
                    "echo البطارية: ${'$'}(dumpsys battery | grep -E 'level|temperature' | tr '\n' ' '); " +
                        "echo; echo الرام: ${'$'}(free -h | sed -n 2p); echo المساحة: ${'$'}(df -h /data | tail -1)"
                )
            }),

        Feature("crashes", "سجل الأعطال", "آخر أعطال التطبيقات وأسبابها", "بدون", INFO,
            run = { MiftahShell.text("dumpsys dropbox --print data_app_crash | tail -40") }),

        Feature("refresh", "توفير معدل التحديث", "يحدّ الشاشة على ٦٠ هرتز لتوفير البطارية", "آمنة", TOGGLE,
            isOn = { MiftahShell.text("settings get system peak_refresh_rate").trim().startsWith("60") },
            setOn = { on ->
                if (on) MiftahShell.run("settings put system peak_refresh_rate 60")
                else MiftahShell.run("settings delete system peak_refresh_rate")
            }),

        Feature("terminal", "سطر الأوامر", "نفّذ أي أمر شل وشوف النتيجة", "بدون", INPUT,
            hint = "اكتب الأمر، مثال: dumpsys wifi | head -5",
            runWith = { cmd -> if (cmd.isBlank()) "اكتب أمر" else MiftahShell.run(cmd).out }),

        Feature("library", "مكتبة الأوامر", "أوامر جاهزة تغطي أهم الفحوصات", "بدون", PRESETS,
            presets = listOf(
                "استهلاك الرام" to "dumpsys meminfo | head -25",
                "أكبر التطبيقات" to "pm list packages -3 --show-versioncode | head -20",
                "حالة الواي فاي" to "dumpsys wifi | grep -i 'mWifiInfo' | head -3",
                "مستخدمي الجهاز" to "pm list users",
                "إعدادات الشاشة" to "wm size; wm density",
                "المنافذ المفتوحة" to "ss -ltn 2>/dev/null | head -10",
                "الإشعارات المعلّقة" to "dumpsys notification --noredact | grep -c NotificationRecord",
                "العمليات الأثقل" to "top -n 1 -m 8 -s 9",
                "مساحة التخزين" to "df -h | head -8",
                "خصائص الجهاز" to "getprop ro.product.model; getprop ro.build.version.release"
            ))
    )
}
