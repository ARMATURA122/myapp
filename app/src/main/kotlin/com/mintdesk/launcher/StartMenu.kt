package com.mintdesk.launcher

import android.content.Context
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** Меню «Пуск» в стиле Mint: слева быстрые пункты, справа поиск и список всех приложений. */
class StartMenu(
    ctx: Context,
    private val prefs: Prefs,
    private val apps: List<AppInfo>,
    sidebar: List<Pair<String, () -> Unit>>,
    private val onApp: (AppInfo) -> Unit
) : LinearLayout(ctx) {
    private var shown: List<AppInfo> = apps
    private val list = ListView(ctx)

    private val adapter = object : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(p: Int): Any = shown[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, v: View?, parent: ViewGroup?): View {
            val row = (v as? LinearLayout) ?: makeRow()
            val a = shown[p]
            (row.getChildAt(0) as ImageView).setImageDrawable(a.icon)
            (row.getChildAt(1) as TextView).text = a.label
            return row
        }
    }

    private fun makeRow(): LinearLayout {
        val row = LinearLayout(context)
        row.orientation = HORIZONTAL
        row.gravity = android.view.Gravity.CENTER_VERTICAL
        row.setPadding(dp(10), dp(6), dp(10), dp(6))
        row.addView(ImageView(context), LayoutParams(dp(32), dp(32)))
        val t = TextView(context)
        t.setTextColor(prefs.fg)
        t.textSize = 15f
        t.maxLines = 1
        row.addView(t, LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12) })
        return row
    }

    init {
        orientation = HORIZONTAL
        background = roundedBg(prefs.bg, dp(12), dp(1), prefs.accent)
        elevation = dp(10).toFloat()

        val side = LinearLayout(ctx)
        side.orientation = VERTICAL
        side.setPadding(dp(8), dp(10), dp(8), dp(10))
        side.setBackgroundColor(0x22000000)
        for ((name, action) in sidebar) {
            val b = TextView(ctx)
            b.text = name
            b.setTextColor(prefs.fg)
            b.textSize = 14f
            b.setPadding(dp(10), dp(12), dp(10), dp(12))
            b.setOnClickListener { action() }
            side.addView(b, LayoutParams(MATCH, WRAP))
        }
        addView(side, LayoutParams(dp(150), MATCH))

        val right = LinearLayout(ctx)
        right.orientation = VERTICAL
        right.setPadding(dp(10), dp(10), dp(10), dp(10))

        val search = EditText(ctx)
        search.hint = "Поиск приложений"
        search.setHintTextColor(Color.GRAY)
        search.setTextColor(prefs.fg)
        search.textSize = 15f
        search.isSingleLine = true
        search.setPadding(dp(12), dp(8), dp(12), dp(8))
        search.background = roundedBg(prefs.bar2, dp(8), dp(1), prefs.accent)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim() ?: ""
                shown = if (q.isEmpty()) apps else apps.filter { it.label.contains(q, true) }
                adapter.notifyDataSetChanged()
            }
        })
        right.addView(search, LayoutParams(MATCH, WRAP))

        list.adapter = adapter
        list.divider = null
        list.dividerHeight = 0
        list.setOnItemClickListener { _, _, pos, _ -> onApp(shown[pos]) }
        right.addView(list, LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(8) })

        addView(right, LayoutParams(0, MATCH, 1f))
    }
}
