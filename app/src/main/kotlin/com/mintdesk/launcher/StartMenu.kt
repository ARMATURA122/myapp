package com.mintdesk.launcher

import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Меню-сетка приложений с поиском. Долгий тап по приложению: закрепить. */
class StartMenu(
    ctx: Context,
    private val prefs: Prefs,
    private val apps: List<AppInfo>,
    actions: List<Pair<String, () -> Unit>>,
    private val onApp: (AppInfo) -> Unit,
    private val onLong: (AppInfo) -> Unit
) : LinearLayout(ctx) {
    private var shown: List<AppInfo> = apps
    private val grid = GridView(ctx)

    private val adapter = object : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(p: Int): Any = shown[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, v: View?, parent: ViewGroup?): View {
            val cell = (v as? LinearLayout) ?: makeCell()
            val a = shown[p]
            (cell.getChildAt(0) as ImageView).setImageDrawable(a.icon)
            (cell.getChildAt(1) as TextView).text = a.label
            return cell
        }
    }

    private fun makeCell(): LinearLayout {
        val c = LinearLayout(context)
        c.orientation = VERTICAL
        c.gravity = Gravity.CENTER_HORIZONTAL
        c.setPadding(dp(4), dp(10), dp(4), dp(6))
        c.addView(ImageView(context), LayoutParams(dp(50), dp(50)))
        val t = TextView(context)
        t.setTextColor(prefs.fg)
        t.textSize = 12f
        t.maxLines = 2
        t.gravity = Gravity.CENTER
        t.setPadding(0, dp(4), 0, 0)
        c.addView(t, LayoutParams(MATCH, WRAP))
        return c
    }

    init {
        orientation = VERTICAL
        background = glassBg(prefs, ctx, prefs.radius + 8)
        elevation = dp(14).toFloat()
        setPadding(dp(16), dp(16), dp(16), dp(12))

        val search = EditText(ctx)
        search.hint = "Поиск приложений"
        search.setHintTextColor(Color.GRAY)
        search.setTextColor(prefs.fg)
        search.textSize = 15f
        search.isSingleLine = true
        search.setPadding(dp(16), dp(10), dp(16), dp(10))
        search.background = roundedBg(prefs.soft, dp(24), dp(1), prefs.hair)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim() ?: ""
                shown = if (q.isEmpty()) apps else apps.filter { it.label.contains(q, true) }
                adapter.notifyDataSetChanged()
            }
        })
        addView(search, LayoutParams(MATCH, WRAP))

        grid.numColumns = 6
        grid.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        grid.adapter = adapter
        grid.setOnItemClickListener { _, _, pos, _ -> onApp(shown[pos]) }
        grid.setOnItemLongClickListener { _, _, pos, _ -> onLong(shown[pos]); true }
        addView(grid, LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(10) })

        val row = LinearLayout(ctx)
        row.gravity = Gravity.CENTER
        for ((name, action) in actions) {
            val b = TextView(ctx)
            b.text = name
            b.textSize = 13f
            b.setTextColor(prefs.fg)
            b.gravity = Gravity.CENTER
            b.setPadding(dp(16), dp(8), dp(16), dp(8))
            b.background = roundedBg(prefs.soft, dp(18), dp(1), prefs.hair)
            b.setOnClickListener { action() }
            row.addView(b, LayoutParams(WRAP, WRAP).apply { leftMargin = dp(5); rightMargin = dp(5) })
        }
        addView(row, LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
    }
}
