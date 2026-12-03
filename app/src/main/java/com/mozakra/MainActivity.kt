package com.mozakra

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

val Green = Color(0xFF14532D)
val Orange = Color(0xFFD97B29)
val Paper = Color(0xFFF2F6F0)

data class Subj(val ar: String, val en: String, val hours: Int)
data class Tpl(val id: String, val ar: String, val en: String, val subjects: List<Subj>)

// Ready-made schedules. These are GENERIC study templates written by the developer,
// not official ministry schedules. The listing and the app say this explicitly.
val TEMPLATES = listOf(
  Tpl("than_sci", "تالتة ثانوي - علمي علوم", "3rd Secondary - Science (Biology)", listOf(
    Subj("فيزياء", "Physics", 5), Subj("كيمياء", "Chemistry", 4), Subj("أحياء", "Biology", 4),
    Subj("رياضيات", "Math", 3), Subj("لغة عربية", "Arabic", 2), Subj("لغة إنجليزية", "English", 2))),
  Tpl("than_math", "تالتة ثانوي - علمي رياضة", "3rd Secondary - Science (Math)", listOf(
    Subj("رياضيات", "Math", 6), Subj("فيزياء", "Physics", 5), Subj("كيمياء", "Chemistry", 3),
    Subj("لغة عربية", "Arabic", 2), Subj("لغة إنجليزية", "English", 2))),
  Tpl("than_arts", "تالتة ثانوي - أدبي", "3rd Secondary - Arts", listOf(
    Subj("تاريخ", "History", 5), Subj("جغرافيا", "Geography", 5), Subj("فلسفة ومنطق", "Philosophy & Logic", 4),
    Subj("علم نفس واجتماع", "Psychology & Sociology", 3), Subj("لغة عربية", "Arabic", 3), Subj("لغة إنجليزية", "English", 2))),
  Tpl("prep3", "تالتة إعدادي", "3rd Preparatory", listOf(
    Subj("رياضيات", "Math", 4), Subj("علوم", "Science", 4), Subj("لغة عربية", "Arabic", 3),
    Subj("لغة إنجليزية", "English", 3), Subj("دراسات اجتماعية", "Social Studies", 2))),
  Tpl("general", "نموذج عام لأي سنة", "General template (any year)", listOf(
    Subj("المادة الأساسية", "Main subject", 4), Subj("المادة التانية", "Second subject", 3),
    Subj("مراجعة أسبوعية", "Weekly review", 2)))
)

object Store {
  private var p: android.content.SharedPreferences? = null
  // Everything the UI reads is real Compose state, backed by SharedPreferences.
  // (Plain prefs reads do not recompose the UI; state does.)
  val langState = mutableStateOf("ar")
  val examState = mutableStateOf("")
  val planState = mutableStateOf("[]")
  val doneState = mutableStateOf("{}")
  fun init(c: Context) {
    if (p == null) {
      p = c.getSharedPreferences("mozakra", Context.MODE_PRIVATE)
      langState.value = p!!.getString("lang", "ar")!!
      examState.value = p!!.getString("exam", "")!!
      planState.value = p!!.getString("plan", "[]")!!
      doneState.value = p!!.getString("done", "{}")!!
    }
  }
  var lang: String
    get() = langState.value
    set(v) { p?.edit()?.putString("lang", v)?.apply(); langState.value = v }
  var examDate: String
    get() = examState.value
    set(v) { p?.edit()?.putString("exam", v)?.apply(); examState.value = v }
  fun plan(): JSONArray = try { JSONArray(planState.value) } catch (e: Exception) { JSONArray() }
  fun setPlan(a: JSONArray) { p?.edit()?.putString("plan", a.toString())?.apply(); planState.value = a.toString() }
  fun done(): JSONObject = try { JSONObject(doneState.value) } catch (e: Exception) { JSONObject() }
  fun setDone(o: JSONObject) { p?.edit()?.putString("done", o.toString())?.apply(); doneState.value = o.toString() }
}

fun currentPlan(): List<Subj> {
  val a = Store.plan()
  return (0 until a.length()).map {
    val o = a.getJSONObject(it)
    Subj(o.getString("ar"), o.optString("en", o.getString("ar")), o.getInt("hours"))
  }
}

fun savePlan(subjects: List<Subj>) {
  val a = JSONArray()
  for (s in subjects) a.put(JSONObject().put("ar", s.ar).put("en", s.en).put("hours", s.hours))
  Store.setPlan(a)
}

// Egyptian week: Saturday is the first study day. Friday (index 6) is a light rest/review day.
fun dayIndex(d: LocalDate): Int = (d.dayOfWeek.value + 1) % 7

fun weekSchedule(plan: List<Subj>): List<List<Subj>> {
  val days = MutableList(7) { mutableListOf<Subj>() }
  var day = 0
  for (s in plan) {
    var left = s.hours
    while (left > 0) {
      val d = day % 6
      val i = days[d].indexOfFirst { it.ar == s.ar }
      if (i < 0) days[d].add(Subj(s.ar, s.en, 1)) else days[d][i] = days[d][i].copy(hours = days[d][i].hours + 1)
      left--; day++
    }
  }
  return days
}

fun doneSet(d: LocalDate): Set<String> {
  val a = Store.done().optJSONArray(d.toString()) ?: return emptySet()
  return (0 until a.length()).map { a.getString(it) }.toSet()
}

fun setSubjectDone(d: LocalDate, key: String, on: Boolean) {
  val all = Store.done()
  val cur = doneSet(d).toMutableSet()
  if (on) cur.add(key) else cur.remove(key)
  val a = JSONArray(); cur.forEach { a.put(it) }
  all.put(d.toString(), a)
  Store.setDone(all)
}

fun dayComplete(d: LocalDate, plan: List<Subj>): Boolean {
  val tasks = weekSchedule(plan)[dayIndex(d)]
  if (tasks.isEmpty()) return true
  val done = doneSet(d)
  return tasks.all { done.contains(it.ar) }
}

fun streak(plan: List<Subj>): Int {
  if (plan.isEmpty()) return 0
  var s = 0
  var d = LocalDate.now()
  if (!dayComplete(d, plan)) d = d.minusDays(1)
  while (dayComplete(d, plan)) { s++; d = d.minusDays(1) }
  return s
}

val DAYS_AR = listOf("السبت", "الأحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة")
val DAYS_EN = listOf("Saturday", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday")

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    Store.init(this)
    setContent { MozakraApp() }
  }
}

@Composable
fun MozakraApp() {
  var reload by remember { mutableStateOf(0) }
  var tab by remember { mutableStateOf(0) }
  val lang = Store.lang
  val isAr = lang == "ar"
  fun t(ar: String, en: String) = if (isAr) ar else en
  MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Orange, background = Paper, surface = Color.White)) {
    Scaffold(
      bottomBar = {
        NavigationBar(containerColor = Color.White) {
          NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Text("🏠") }, label = { Text(t("الرئيسية", "Home")) })
          NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Text("📚") }, label = { Text(t("الجداول", "Plans")) })
          NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Text("⚙️") }, label = { Text(t("الإعدادات", "Settings")) })
        }
      }
    ) { pad ->
      Box(Modifier.padding(pad).fillMaxSize()) {
        when (tab) {
          0 -> HomeTab(isAr, reload, onReload = { reload++ }, onGoPlans = { tab = 1 })
          1 -> PlansTab(isAr, reload, onReload = { reload++ }, onGoHome = { tab = 0 })
          else -> SettingsTab(isAr, reload, onReload = { reload++ })
        }
      }
    }
  }
}

@Composable
fun CardBox(content: @Composable ColumnScope.() -> Unit) {
  Card(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
    Column(Modifier.padding(14.dp), content = content)
  }
}

@Composable
fun HomeTab(isAr: Boolean, reload: Int, onReload: () -> Unit, onGoPlans: () -> Unit) {
  fun t(ar: String, en: String) = if (isAr) ar else en
  val plan = currentPlan()
  val today = LocalDate.now()
  val todayTasks = if (plan.isEmpty()) emptyList() else weekSchedule(plan)[dayIndex(today)]
  val done = doneSet(today)
  val s = streak(plan)
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    Spacer(Modifier.height(14.dp))
    Text(t("أهلًا! يلا نذاكر 💪", "Welcome! Let's study 💪"), Modifier.padding(horizontal = 16.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Green)
    Spacer(Modifier.height(8.dp))
    if (plan.isNotEmpty()) {
      CardBox {
        Text(if (s > 0) t("🔥 $s يوم ورا بعض - كمل!", "🔥 $s days in a row - keep going!") else t("ابدأ سلسلتك النهاردة", "Start your streak today"), fontWeight = FontWeight.Bold, color = Orange, fontSize = 16.sp)
      }
    }
    if (Store.examDate.isNotBlank()) {
      val daysLeft = try { ChronoUnit.DAYS.between(today, LocalDate.parse(Store.examDate)) } catch (e: Exception) { null }
      if (daysLeft != null) CardBox {
        Text(if (daysLeft >= 0) t("فاضل $daysLeft يوم على الامتحان", "$daysLeft days to the exam") else t("الامتحان عدّى - ربنا يوفقك", "Exam date passed - best of luck"), fontWeight = FontWeight.Bold, color = Green, fontSize = 16.sp)
      }
    }
    if (plan.isEmpty()) {
      CardBox {
        Text(t("لسه مفيش جدول", "No plan yet"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(4.dp))
        Text(t("اختار نموذج جاهز لسنتك الدراسية أو اعمل جدولك بنفسك.", "Pick a ready template for your grade or build your own plan."))
        Spacer(Modifier.height(8.dp))
        Button(onClick = onGoPlans, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text(t("اختار جدول", "Pick a plan")) }
      }
    } else {
      CardBox {
        val dIdx = dayIndex(today)
        Text(t("مهام النهاردة", "Today's tasks") + " (" + (if (isAr) DAYS_AR[dIdx] else DAYS_EN[dIdx]) + ")", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))
        if (dIdx == 6) {
          Text(t("النهاردة مراجعة خفيفة أو راحة - استريح وانت مرتاح", "Today is a light review or rest day"))
        } else if (todayTasks.isEmpty()) {
          Text(t("مفيش مهام النهاردة", "No tasks today"))
        } else {
          for (task in todayTasks) {
            val checked = done.contains(task.ar)
            Row(Modifier.fillMaxWidth().clickable { setSubjectDone(today, task.ar, !checked); onReload() }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(checked = checked, onCheckedChange = { setSubjectDone(today, task.ar, it); onReload() })
              Text((if (isAr) task.ar else task.en) + " - " + t("${task.hours} ساعة", "${task.hours} h"), fontSize = 15.sp,
                color = if (checked) Color.Gray else Color.Unspecified)
            }
          }
        }
      }
      CardBox {
        Text(t("جدول الأسبوع", "Your week"), fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(6.dp))
        val week = weekSchedule(plan)
        for (i in 0..6) {
          val line = week[i].joinToString(" + ") { (if (isAr) it.ar else it.en) + " " + it.hours + t("س", "h") }
          Text((if (isAr) DAYS_AR[i] else DAYS_EN[i]) + ": " + if (line.isBlank()) t("راحة / مراجعة خفيفة", "rest / light review") else line,
            fontSize = 14.sp, fontWeight = if (i == dayIndex(today)) FontWeight.Bold else FontWeight.Normal,
            color = if (i == dayIndex(today)) Green else Color.DarkGray)
        }
      }
    }
    BannerAd()
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
fun PlansTab(isAr: Boolean, reload: Int, onReload: () -> Unit, onGoHome: () -> Unit) {
  fun t(ar: String, en: String) = if (isAr) ar else en
  val plan = currentPlan()
  var newSubj by remember { mutableStateOf("") }
  var newHours by remember { mutableStateOf(3) }
  val custom = remember { mutableStateListOf<Subj>() }
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    Spacer(Modifier.height(12.dp))
    CardBox {
      Text(t("النماذج الجاهزة دي قوالب عامة للمذاكرة من المطور، مش جداول رسمية من وزارة التعليم.",
        "The ready templates are generic study plans by the developer, not official ministry schedules."),
        fontSize = 13.sp, color = Orange, fontWeight = FontWeight.Bold)
    }
    if (plan.isNotEmpty()) {
      CardBox {
        Text(t("جدولك الحالي", "Your current plan"), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Green)
        Spacer(Modifier.height(4.dp))
        for (s in plan) Text("• " + (if (isAr) s.ar else s.en) + " - " + t("${s.hours} ساعة/أسبوع", "${s.hours} h/week"), fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { savePlan(emptyList()); onReload() }) { Text(t("امسح الجدول", "Clear plan")) }
      }
    }
    Text(t("نماذج جاهزة", "Ready templates"), Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Green)
    for (tpl in TEMPLATES) {
      CardBox {
        Text(if (isAr) tpl.ar else tpl.en, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(4.dp))
        for (s in tpl.subjects) Text("• " + (if (isAr) s.ar else s.en) + " - " + t("${s.hours} ساعة/أسبوع", "${s.hours} h/week"), fontSize = 13.sp, color = Color.DarkGray)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { savePlan(tpl.subjects); onReload(); onGoHome() }, colors = ButtonDefaults.buttonColors(containerColor = Green)) {
          Text(t("استخدم النموذج ده", "Use this template"))
        }
      }
    }
    CardBox {
      Text(t("اعمل جدولك بنفسك", "Build your own plan"), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Green)
      Spacer(Modifier.height(6.dp))
      OutlinedTextField(value = newSubj, onValueChange = { newSubj = it }, modifier = Modifier.fillMaxWidth(),
        label = { Text(t("اسم المادة", "Subject name")) }, singleLine = true)
      Spacer(Modifier.height(6.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t("ساعات في الأسبوع:", "Hours per week:"), Modifier.weight(1f))
        OutlinedButton(onClick = { if (newHours > 1) newHours-- }) { Text("-") }
        Text(" $newHours ", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = { if (newHours < 10) newHours++ }) { Text("+") }
      }
      Spacer(Modifier.height(6.dp))
      Button(onClick = {
        if (newSubj.isNotBlank()) { custom.add(Subj(newSubj.trim(), newSubj.trim(), newHours)); newSubj = "" }
      }, colors = ButtonDefaults.buttonColors(containerColor = Orange)) { Text(t("ضيف المادة", "Add subject")) }
      if (custom.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        for (s in custom) Text("• " + s.ar + " - " + t("${s.hours} ساعة/أسبوع", "${s.hours} h/week"), fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = { savePlan(custom.toList()); custom.clear(); onReload(); onGoHome() }, colors = ButtonDefaults.buttonColors(containerColor = Green)) {
          Text(t("احفظ الجدول", "Save plan"))
        }
      }
    }
    BannerAd()
    Spacer(Modifier.height(12.dp))
  }
}

@Composable
fun SettingsTab(isAr: Boolean, reload: Int, onReload: () -> Unit) {
  fun t(ar: String, en: String) = if (isAr) ar else en
  var exam by remember { mutableStateOf(Store.examDate) }
  val ctx = LocalContext.current
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
    Spacer(Modifier.height(12.dp))
    CardBox {
      Text(t("اللغة", "Language"), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Green)
      Spacer(Modifier.height(6.dp))
      Row {
        Button(onClick = { Store.lang = "ar"; onReload() }, colors = ButtonDefaults.buttonColors(containerColor = if (isAr) Green else Color.LightGray)) { Text("العربية") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = { Store.lang = "en"; onReload() }, colors = ButtonDefaults.buttonColors(containerColor = if (!isAr) Green else Color.LightGray)) { Text("English") }
      }
    }
    CardBox {
      Text(t("تاريخ الامتحان", "Exam date"), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Green)
      Spacer(Modifier.height(4.dp))
      Text(t("اكتبه بالشكل ده: 2027-06-01", "Format: 2027-06-01"), fontSize = 13.sp, color = Color.Gray)
      Spacer(Modifier.height(6.dp))
      OutlinedTextField(value = exam, onValueChange = { exam = it }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      Spacer(Modifier.height(6.dp))
      Button(onClick = { Store.examDate = exam.trim(); onReload() }, colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text(t("احفظ التاريخ", "Save date")) }
    }
    CardBox {
      Text(t("عن التطبيق", "About"), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Green)
      Spacer(Modifier.height(4.dp))
      Text(t("مذاكرة بيشتغل كله من غير نت: جدولك ومهامك وتواريخك متخزنة على موبايلك بس. النماذج الجاهزة قوالب عامة مش جداول رسمية من الوزارة.",
        "Mozakra works fully offline: your plan, tasks and dates live only on your phone. Ready templates are generic, not official ministry schedules."), fontSize = 14.sp)
      Spacer(Modifier.height(8.dp))
      TextButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://omegalampo7-ops.github.io/mozakra/"))) }) {
        Text(t("سياسة الخصوصية", "Privacy policy"), color = Green)
      }
    }
    Spacer(Modifier.height(12.dp))
  }
}
