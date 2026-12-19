package moe.shizuku.manager.miftah

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import java.util.concurrent.Executors

class MiftahCenterActivity : AppCompatActivity() {

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val switches = LinkedHashMap<String, Pair<SwitchCompat, Feature>>()

    private val gold = Color.parseColor("#D4AF37")
    private val bg = Color.parseColor("#121214")
    private val card = Color.parseColor("#1C1C20")
    private val textColor = Color.parseColor("#EDEDED")
    private val subColor = Color.parseColor("#9E9E9E")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(16), dp(20), dp(16), dp(24))
        }

        root.addView(TextView(this).apply {
            text = "مركز المِفتاح"
            setTextColor(gold)
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "٢٥ أداة تحكم حقيقية تشتغل من خلال خدمة المِفتاح"
            setTextColor(subColor)
            textSize = 13f
            setPadding(0, dp(4), 0, dp(12))
        })

        MiftahFeatures.all(this).forEach { root.addView(buildRow(it)) }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildRow(f: Feature): View {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(card)
                setStroke(dp(1), Color.parseColor("#2A2A30"))
            }
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = f.title
            setTextColor(textColor)
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        head.addView(title)

        when (f.type) {
            MiftahFeatures.TOGGLE -> {
                val sw = SwitchCompat(this).apply {
                    isChecked = false  // الحالة الحقيقية تتحمّل في الخلفية بعد فتح الشاشة
                    thumbTintList = android.content.res.ColorStateList.valueOf(gold)
                }
                sw.setOnCheckedChangeListener { _, checked ->
                    val want = checked
                    io.execute {
                        f.setOn?.invoke(want)
                        val actual = f.isOn?.invoke() ?: want
                        main.post {
                            if (sw.isChecked != actual) sw.isChecked = actual
                            toast(if (actual) "اتفعّل: ${f.title}" else "اتقفل: ${f.title}")
                        }
                    }
                }
                switches[f.id] = sw to f
                head.addView(sw)
            }
            else -> {
                val btn = TextView(this).apply {
                    text = when (f.type) {
                        MiftahFeatures.ACTION -> "تنفيذ"
                        MiftahFeatures.INFO -> "اعرض"
                        MiftahFeatures.PRESETS -> "افتح"
                        else -> "اكتب"
                    }
                    setTextColor(gold)
                    textSize = 14f
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.parseColor("#24242A"))
                        setStroke(dp(1), gold)
                    }
                    setOnClickListener { onClickFeature(f) }
                }
                head.addView(btn)
            }
        }
        wrap.addView(head)

        wrap.addView(TextView(this).apply {
            text = f.desc
            setTextColor(subColor)
            textSize = 13f
            setPadding(0, dp(6), 0, 0)
        })

        wrap.addView(TextView(this).apply {
            text = "الصلاحية: ${f.badge}"
            setTextColor(Color.parseColor("#6E6E75"))
            textSize = 11f
            setPadding(0, dp(4), 0, 0)
        })
        return wrap
    }

    private fun onClickFeature(f: Feature) {
        when (f.type) {
            MiftahFeatures.ACTION -> {
                io.execute {
                    val out = try { f.run?.invoke() ?: "" } catch (t: Throwable) { t.message ?: "فشل" }
                    main.post { toast(out.ifBlank { "تم" }) }
                }
            }
            MiftahFeatures.INFO -> {
                io.execute {
                    val out = try { f.run?.invoke() ?: "" } catch (t: Throwable) { t.message ?: "فشل" }
                    main.post { dialog(f.title, out.ifBlank { "مفيش نتيجة" }) }
                }
            }
            MiftahFeatures.INPUT -> askInput(f)
            MiftahFeatures.PRESETS -> showPresets(f)
        }
    }

    private fun askInput(f: Feature) {
        val input = EditText(this).apply {
            hint = f.hint
            setTextColor(textColor)
            setHintTextColor(subColor)
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        AlertDialog.Builder(this)
            .setTitle(f.title)
            .setView(input)
            .setPositiveButton("نفّذ") { _, _ ->
                val value = input.text.toString()
                io.execute {
                    val out = try { f.runWith?.invoke(value) ?: "" } catch (t: Throwable) { t.message ?: "فشل" }
                    main.post { dialog(f.title, out.ifBlank { "تم" }) }
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun showPresets(f: Feature) {
        val names = f.presets.map { it.first }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(f.title)
            .setItems(names) { _, which ->
                val cmd = f.presets[which].second
                io.execute {
                    val out = try { MiftahShell.run(cmd).out } catch (t: Throwable) { t.message ?: "فشل" }
                    main.post { dialog(f.presets[which].first, out.ifBlank { "مفيش نتيجة" }) }
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun dialog(title: String, body: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(body)
            .setPositiveButton("تم", null)
            .show()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        switches.forEach { (_, pair) ->
            val (sw, f) = pair
            io.execute {
                val state = try { f.isOn?.invoke() } catch (t: Throwable) { null }
                if (state != null) main.post { if (sw.isChecked != state) sw.isChecked = state }
            }
        }
    }

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }
}
