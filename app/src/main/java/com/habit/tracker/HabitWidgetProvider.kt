package com.habit.tracker
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.*

class HabitWidgetProvider : AppWidgetProvider() {
  companion object {
    const val ACTION_TOGGLE = "com.habit.tracker.ACTION_TOGGLE"
    const val ACTION_REROLL = "com.habit.tracker.ACTION_REROLL"
    private const val PREFS = "habit_widget_prefs"
    private val TASKS = listOf(
      "Отожмись 20 раз","Присядь 10 раз","Присядь 30 раз","Планка 1 минуту",
      "Глава из Евангелия","Утренняя молитва 5 мин","Прочитай 1 псалом",
      "10 мин тишины","Мысли в дневник","3 благодарности","Цель на завтра",
      "Выучи 5 новых слов","15 страниц книги","30 мин учёбы/кода",
      "Вода 2 л за день","Лечь до 00:00","Стакан воды утром","Проветри комнату",
      "Прогулка 20 мин","Растяжка 10 мин","Заправь кровать","Без сахара",
      "Доброе дело тайно","Пресс 25 раз","Порядок на столе","Урок дня"
    )
    private fun todayKey() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun yestKey() = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR,-1) }.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it.time) }
    private fun ruDate(): String {
      val c = Calendar.getInstance()
      val w = arrayOf("Вс","Пн","Вт","Ср","Чт","Пт","Сб")[c.get(Calendar.DAY_OF_WEEK)-1]
      val m = arrayOf("янв","фев","мар","апр","мая","июн","июл","авг","сен","окт","ноя","дек")[c.get(Calendar.MONTH)]
      return "$w, ${c.get(Calendar.DAY_OF_MONTH)} $m ${c.get(Calendar.YEAR)}"
    }
    private fun ensure(ctx: Context) {
      val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      if (p.getString("date","") != todayKey() || p.getString("tasks","").isNullOrEmpty()) {
        p.edit().putString("date", todayKey()).putString("tasks", TASKS.shuffled().take(8).joinToString("||")).putString("done","0,0,0,0,0,0,0,0").apply()
      }
    }
    private fun toggle(ctx: Context, i: Int) {
      ensure(ctx); val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      val d = p.getString("done","0,0,0,0,0,0,0,0")!!.split(",").map { it=="1" }.toMutableList()
      if (i !in d.indices) return; d[i] = !d[i]
      val ed = p.edit().putString("done", d.joinToString(",") { if(it)"1" else "0" })
      if (d.all { it } && p.getString("last_done","") != todayKey()) {
        val st = if (p.getString("last_done","") == yestKey()) p.getInt("streak",0)+1 else 1
        ed.putInt("streak", st).putString("last_done", todayKey())
      }; ed.apply()
    }
    fun refreshAll(ctx: Context) {
      val m = AppWidgetManager.getInstance(ctx)
      m.getAppWidgetIds(ComponentName(ctx, HabitWidgetProvider::class.java)).forEach { upd(ctx, m, it) }
    }
    private fun upd(ctx: Context, m: AppWidgetManager, id: Int) {
      ensure(ctx); val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      val tasks = p.getString("tasks","")!!.split("||").filter { it.isNotEmpty() }
      val done = p.getString("done","0,0,0,0,0,0,0,0")!!.split(",").map { it=="1" }
      val st = p.getInt("streak",0)
      val stage = if (!(0..2).all{done.getOrElse(it){false}}) 0 else if (!(3..5).all{done.getOrElse(it){false}}) 1 else 2
      val start = if (stage==0) 0 else if (stage==1) 3 else 6
      val cnt = if (stage==2) 2 else 3; val tot = done.count{it}
      val sDone = (start until start+cnt).count{done.getOrElse(it){false}}
      val ttl = if (stage==0) "Этап 1 • Старт" else if (stage==1) "Этап 2 • Ещё 3" else if (tot==8) "Готово! 8/8" else "Финал • 2 зад."
      val v = RemoteViews(ctx.packageName, R.layout.widget_habits)
      v.setTextViewText(R.id.widget_date, ruDate())
      v.setTextViewText(R.id.widget_streak, "🔥 $st дн.")
      v.setTextViewText(R.id.widget_stage, "$ttl ($sDone/$cnt • всего $tot/8)")
      val f = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      v.setOnClickPendingIntent(R.id.widget_header, PendingIntent.getActivity(ctx, 100, Intent(ctx, MainActivity::class.java), f))
      v.setOnClickPendingIntent(R.id.btn_reroll, PendingIntent.getBroadcast(ctx, 200, Intent(ctx, HabitWidgetProvider::class.java).apply{action=ACTION_REROLL}, f))
      val rows = arrayOf(R.id.row_0, R.id.row_1, R.id.row_2)
      val txts = arrayOf(R.id.task_text_0, R.id.task_text_1, R.id.task_text_2)
      val btns = arrayOf(R.id.task_btn_0, R.id.task_btn_1, R.id.task_btn_2)
      for (s in 0..2) if (s>=cnt || start+s>=tasks.size) v.setViewVisibility(rows[s], View.GONE) else {
        val gi = start+s; val ok = done.getOrElse(gi){false}
        v.setViewVisibility(rows[s], View.VISIBLE); v.setTextViewText(txts[s], tasks[gi])
        v.setTextColor(txts[s], Color.parseColor(if(ok)"#A28AAE" else "#FFF8EE"))
        v.setTextViewText(btns[s], if(ok)"✓" else "+")
        v.setTextColor(btns[s], Color.parseColor(if(ok)"#251530" else "#F6C959"))
        v.setInt(btns[s], "setBackgroundResource", if(ok) R.drawable.btn_circle_on else R.drawable.btn_circle_off)
        val pi = PendingIntent.getBroadcast(ctx, 300+gi, Intent(ctx, HabitWidgetProvider::class.java).apply{action=ACTION_TOGGLE;putExtra("idx",gi)}, f)
        v.setOnClickPendingIntent(btns[s], pi); v.setOnClickPendingIntent(rows[s], pi)
      }
      m.updateAppWidget(id, v)
    }
  }
  override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { ids.forEach{upd(c,m,it)} }
  override fun onReceive(c: Context, i: Intent) {
    super.onReceive(c, i)
    if (i.action==ACTION_TOGGLE) { val x=i.getIntExtra("idx",-1); if(x>=0){toggle(c,x);refreshAll(c)} }
    if (i.action==ACTION_REROLL) { c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString("date",todayKey()).putString("tasks",TASKS.shuffled().take(8).joinToString("||")).putString("done","0,0,0,0,0,0,0,0").apply(); refreshAll(c) }
  }
}
