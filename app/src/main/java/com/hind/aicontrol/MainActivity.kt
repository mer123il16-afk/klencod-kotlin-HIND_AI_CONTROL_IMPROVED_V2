package com.hind.aicontrol

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 10, 22)
    private val panel = Color.rgb(23, 24, 43)
    private val purple = Color.rgb(143, 105, 255)
    private val muted = Color.rgb(170, 174, 199)
    private lateinit var appSpinner: Spinner
    private lateinit var command: EditText
    private lateinit var status: TextView
    private lateinit var planBox: LinearLayout
    private lateinit var historyBox: LinearLayout
    private var currentPlan: List<String> = emptyList()
    private var selectedPackage: String? = null

    data class AppEntry(val label: String, val packageName: String) { override fun toString() = label }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        renderHistory()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(20), dp(18), dp(18)); setBackgroundColor(bg); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(label("HIND AI CONTROL", 26f, true).apply { gravity = Gravity.CENTER; setTextColor(Color.WHITE) })
        content.addView(label("مساعد تنفيذ المهام داخل تطبيقات أندرويد", 14f).apply { gravity = Gravity.CENTER; setTextColor(muted) })
        content.addView(section("التطبيقات المتاحة"))
        appSpinner = Spinner(this)
        refreshApps()
        content.addView(card(appSpinner))
        content.addView(button("تحديث قائمة التطبيقات", false) { refreshApps() })
        content.addView(button("منح صلاحية الوصول الاختيارية", true) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        content.addView(label("فعّل HIND AI CONTROL من خدمات إمكانية الوصول. لا تمنح الصلاحية إلا إذا كنت تريد استخدام إجراءات المساعدة داخل التطبيقات.", 12f).apply { setTextColor(muted) })
        content.addView(section("اكتب طلبك"))
        command = EditText(this).apply {
            hint = "مثال: افتح CapCut وأريد تجهيز فيديو ترويجي للعبتي مع انتقالات سينمائية"
            setTextColor(Color.WHITE); setHintTextColor(muted); textSize = 15f; minLines = 4; gravity = Gravity.TOP or Gravity.RIGHT
            setPadding(dp(14), dp(14), dp(14), dp(14)); background = rounded(panel, 14)
        }
        content.addView(command, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        content.addView(button("تحليل الطلب وتجهيز خطة", true) { createPlan() })
        content.addView(section("خطة التنفيذ"))
        planBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        planBox.addView(label("لم يتم تحليل أي طلب بعد.", 13f).apply { setTextColor(muted) })
        content.addView(card(planBox))
        content.addView(button("فتح التطبيق المحدد", false) { launchSelectedApp() })
        content.addView(button("محاولة تنفيذ الإجراء المقترح", true) { runNextAction() })
        status = label("الحالة: جاهز للعمل دون مفتاح API.", 13f).apply { setTextColor(muted) }
        content.addView(card(status))
        content.addView(section("سجل المهام"))
        historyBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(card(historyBox))
        content.addView(button("مسح سجل المهام", false) {
            getSharedPreferences("hind_tasks", MODE_PRIVATE).edit().remove("history").apply()
            renderHistory()
            status.text = "تم مسح سجل المهام المحفوظ على هذا الجهاز."
        })
        content.addView(section("حول الذكاء المحلي"))
        content.addView(label("هذه النسخة تعمل دون مفتاح API أو اتصال بخادم. محلل الأوامر المرفق محلي وقائم على قواعد عربية، وليس نموذجاً لغوياً ضخماً. يمكن إضافة نموذج محلي لاحقاً، لكن ذلك يحتاج ملف نموذج مناسباً وذاكرة ومعالجاً كافيين. لا يمكن ضمان تنفيذ كل وظائف التطبيقات الخارجية لأن واجهاتها تتغير وقد تمنع الأتمتة.", 12f).apply { setTextColor(muted) })
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun refreshApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val previous = selectedPackage ?: (appSpinner.selectedItem as? AppEntry)?.packageName
        val apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { AppEntry(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
        appSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, apps)
        val restoreIndex = apps.indexOfFirst { it.packageName == previous }
        if (restoreIndex >= 0) appSpinner.setSelection(restoreIndex)
        statusIfReady(if (apps.isEmpty()) "لم يتم العثور على تطبيقات قابلة للفتح." else "تم العثور على ${apps.size} تطبيقاً قابلاً للفتح.")
        if (apps.isEmpty()) toast("لم يتم العثور على تطبيقات")
    }

    private fun createPlan() {
        val app = appSpinner.selectedItem as? AppEntry
        val request = command.text.toString().trim()
        if (app == null) { toast("اختر تطبيقاً أولاً"); return }
        if (request.isBlank()) { toast("اكتب طلبك أولاً"); return }
        selectedPackage = app.packageName
        currentPlan = LocalPlanner.plan(app.label, request)
        planBox.removeAllViews()
        planBox.addView(label("التطبيق: ${app.label}", 15f, true))
        planBox.addView(label("الطلب: $request", 13f).apply { setTextColor(muted) })
        currentPlan.forEachIndexed { i, step ->
            planBox.addView(label("${i + 1}. $step", 14f).apply { setTextColor(Color.WHITE) })
        }
        status.text = "تم تجهيز ${currentPlan.size} خطوات مقترحة محلياً. راجعها ثم افتح التطبيق."
        saveHistory("${app.label}: $request")
    }

    private fun launchSelectedApp() {
        val app = appSpinner.selectedItem as? AppEntry ?: return toast("اختر تطبيقاً")
        val launch = packageManager.getLaunchIntentForPackage(app.packageName) ?: return toast("تعذر فتح التطبيق")
        startActivity(launch)
        selectedPackage = app.packageName
        status.text = "تم فتح ${app.label}. استخدم إجراء المساعدة عند ظهور العنصر المطلوب."
    }

    private fun runNextAction() {
        if (currentPlan.isEmpty()) return toast("حلّل طلباً أولاً")
        val phrase = LocalPlanner.targetPhrase(command.text.toString())
        val service = HindAccessibilityService.instance
        if (service == null) {
            status.text = "خدمة الوصول غير مفعّلة. فعّلها من إعدادات أندرويد ثم ارجع للتطبيق."
            return
        }
        AlertDialog.Builder(this)
            .setTitle("تأكيد الإجراء")
            .setMessage("سيحاول التطبيق النقر على عنصر ظاهر يحمل النص «$phrase» داخل النافذة الحالية. راجع الشاشة أولاً؛ لن يتم تنفيذ أي إجراء قبل موافقتك.")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("تأكيد النقرة") { _, _ ->
                val activeService = HindAccessibilityService.instance
                val success = activeService?.clickVisibleText(phrase) == true
                status.text = if (success) "نجحت النقرة على عنصر ظاهر مطابق: $phrase" else "لم يتم العثور على عنصر قابل للنقر باسم '$phrase'. قد تختلف تسمية الزر داخل التطبيق؛ نفّذ الخطوة يدوياً."
            }
            .show()
    }

    private fun statusIfReady(message: String) {
        if (::status.isInitialized) status.text = message
    }

    private fun saveHistory(value: String) {
        val prefs = getSharedPreferences("hind_tasks", MODE_PRIVATE)
        val old = prefs.getString("history", "") ?: ""
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        prefs.edit().putString("history", ("[$stamp] $value" + "\n" + old).lines().take(12).joinToString("\n")).apply()
        renderHistory()
    }

    private fun renderHistory() {
        if (!::historyBox.isInitialized) return
        historyBox.removeAllViews()
        val items = (getSharedPreferences("hind_tasks", MODE_PRIVATE).getString("history", "") ?: "").lines().filter { it.isNotBlank() }
        if (items.isEmpty()) historyBox.addView(label("لا توجد مهام محفوظة.", 12f).apply { setTextColor(muted) })
        items.forEach { historyBox.addView(label("• $it", 12f)) }
    }

    private fun section(s: String) = label(s, 17f, true)
    private fun label(s: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(Color.WHITE); setPadding(dp(3), dp(12), dp(3), dp(8)); if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun card(v: View) = LinearLayout(this).apply { setPadding(dp(12), dp(8), dp(12), dp(8)); background = rounded(panel, 16); addView(v) }
    private fun button(s: String, primary: Boolean, action: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; setTextColor(Color.WHITE); background = rounded(if (primary) purple else panel, 12); setPadding(dp(8), dp(8), dp(8), dp(8)); setOnClickListener { action() }
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}

private object LocalPlanner {
    fun plan(app: String, request: String): List<String> {
        val q = request.lowercase()
        val steps = mutableListOf("فتح تطبيق $app والتأكد من الوصول إلى الشاشة الرئيسية.")
        if (listOf("فيديو", "مونتاج", "مقطع", "ريلز").any { q.contains(it) }) {
            steps += listOf("ابدأ مشروعاً جديداً أو افتح مشروعاً موجوداً.", "استورد الصور ومقاطع الفيديو والصوت التي تختارها.", "رتّب المقاطع على الخط الزمني واضبط القص والانتقالات.", "أضف النصوص والمؤثرات والموسيقى التي تملك حق استخدامها.", "عاين النتيجة ثم صدّرها بالجودة المناسبة.")
        } else if (listOf("صورة", "تصميم", "بوستر", "شعار", "ثَمبنيل").any { q.contains(it) }) {
            steps += listOf("أنشئ تصميماً جديداً واختر أبعاد العمل.", "أضف الصور والعناصر والنصوص المطلوبة.", "اضبط الألوان والخطوط والمحاذاة.", "عاين التصميم ثم احفظه أو صدّره.")
        } else {
            steps += listOf("افتح القسم المناسب داخل التطبيق.", "نفّذ التعديلات المطلوبة مع مراجعة كل خطوة.", "احفظ العمل وتأكد من ظهور النتيجة النهائية.")
        }
        steps += "تحقق من حفظ المشروع والملفات قبل إغلاق التطبيق."
        return steps
    }
    fun targetPhrase(request: String): String {
        val q = request.lowercase()
        return when {
            q.contains("مشروع") || q.contains("فيديو") || q.contains("مونتاج") -> "مشروع جديد"
            q.contains("حفظ") -> "حفظ"
            q.contains("تصدير") -> "تصدير"
            else -> "التالي"
        }
    }
}