package com.example.mydesktop

import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged

/** Компактное меню «Пуск» в стиле Windows 11: поиск, закреплённые, недавние, все приложения. */
class StartMenuView(private val act: MainActivity) : LinearLayout(act) {
    private val search = EditText(act)
    private val homeScroll = ScrollView(act)
    private val homeCol = LinearLayout(act)
    private val listBox = LinearLayout(act)
    private val backRow = act.mkText("‹  Закреплённые", 12.5f, Ui.ACCENT, true)
    private val listView = ListView(act)
    private var shown: List<AppEntry> = emptyList()
    private var allMode = false
    private val adapter = ListAdapter()

    init {
        orientation = VERTICAL
        background = act.roundRect(Ui.PANEL, 14)
        setPadding(dp(12), dp(12), dp(12), dp(8))
        isClickable = true
        elevation = dp(10).toFloat()

        search.hint = "Поиск приложений"
        search.setHintTextColor(0x88FFFFFF.toInt())
        search.setTextColor(Color.WHITE)
        search.textSize = 13.5f
        search.isSingleLine = true
        search.imeOptions = EditorInfo.IME_ACTION_SEARCH
        search.background = act.roundRect(Ui.FIELD, 18)
        search.setPadding(dp(14), 0, dp(14), 0)
        search.doAfterTextChanged { onQuery(it?.toString().orEmpty()) }
        search.setOnEditorActionListener { _, _, _ ->
            shown.firstOrNull()?.let { act.openApp(it, false) }
            true
        }
        addView(search, LinearLayout.LayoutParams(MATCH, dp(36)))

        val body = android.widget.FrameLayout(act)
        homeCol.orientation = VERTICAL
        homeScroll.isVerticalScrollBarEnabled = false
        homeScroll.addView(homeCol)
        body.addView(homeScroll, ViewGroup.LayoutParams(MATCH, MATCH))

        listBox.orientation = VERTICAL
        backRow.setPadding(dp(6), dp(8), dp(6), dp(8))
        backRow.setOnClickListener { allMode = false; search.setText(""); showHome() }
        listBox.addView(backRow)
        listView.divider = null
        listView.adapter = adapter
        listView.overScrollMode = View.OVER_SCROLL_NEVER
        listView.setOnItemClickListener { _, _, pos, _ -> act.openApp(shown[pos], false) }
        listView.setOnItemLongClickListener { _, v, pos, _ -> act.showAppMenu(v, shown[pos]); true }
        listBox.addView(listView, LinearLayout.LayoutParams(MATCH, 0, 1f))
        listBox.visibility = View.GONE
        body.addView(listBox, ViewGroup.LayoutParams(MATCH, MATCH))
        addView(body, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(8) })

        // нижняя панель
        val bottom = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
        bottom.addView(footerBtn("📁  Проводник") { act.openExplorer() })
        bottom.addView(footerBtn("⚙  Параметры") { act.openSettings(0) })
        bottom.addView(footerBtn("🔒") { Commands.run(act, "lock") })
        addView(bottom, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
    }

    private fun footerBtn(text: String, onClick: () -> Unit): TextView =
        act.mkText(text, 12.5f).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = act.rippleBg(8)
            setOnClickListener {
                act.hideAllPublic()
                onClick()
            }
        }

    // ------------------------------------------------------------ состояние

    fun onShow() {
        allMode = false
        search.setText("")
        refresh()
        showHome()
    }

    fun focusSearch() {
        search.requestFocus()
    }

    fun refresh() {
        buildHome()
        onQuery(search.text?.toString().orEmpty())
    }

    private fun showHome() {
        homeScroll.visibility = View.VISIBLE
        listBox.visibility = View.GONE
        homeScroll.scrollTo(0, 0)
    }

    private fun showList(list: List<AppEntry>, withBack: Boolean) {
        shown = list
        adapter.notifyDataSetChanged()
        backRow.visibility = if (withBack) View.VISIBLE else View.GONE
        homeScroll.visibility = View.GONE
        listBox.visibility = View.VISIBLE
    }

    private fun onQuery(q: String) {
        val s = q.trim().lowercase()
        when {
            s.isNotEmpty() -> showList(
                act.apps.filter { it.label.lowercase().contains(s) || it.pkg.lowercase().contains(s) },
                false
            )
            allMode -> showList(act.apps, true)
            else -> showHome()
        }
    }

    // ------------------------------------------------------------ главная

    private fun buildHome() {
        homeCol.removeAllViews()

        val head = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(act.mkText("Закреплённые", 12.5f, Ui.TEXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(
            act.mkText("Все приложения  ›", 12f, Ui.ACCENT).apply {
                setPadding(dp(8), dp(4), dp(4), dp(4))
                setOnClickListener {
                    allMode = true
                    showList(act.apps, true)
                }
            }
        )
        homeCol.addView(head, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })

        val pinned = act.resolveKeys(act.prefs.startPins)
        if (pinned.isEmpty()) {
            homeCol.addView(
                act.mkText("Здесь пока пусто. Откройте «Все приложения», зажмите значок и выберите «В меню Пуск».", 12f, Ui.MUTED),
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) }
            )
        } else {
            addGrid(pinned)
        }

        val recent = act.resolveKeys(act.prefs.recents).take(4)
        if (recent.isNotEmpty()) {
            homeCol.addView(
                act.mkText("Недавние", 12.5f, Ui.TEXT, true),
                LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(14); bottomMargin = dp(2) }
            )
            addGrid(recent)
        }
    }

    private fun addGrid(apps: List<AppEntry>) {
        for (chunk in apps.chunked(4)) {
            val row = LinearLayout(act)
            for (a in chunk) row.addView(cell(a), LinearLayout.LayoutParams(0, WRAP, 1f))
            for (i in chunk.size until 4) row.addView(View(act), LinearLayout.LayoutParams(0, 1, 1f))
            homeCol.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        }
    }

    private fun cell(app: AppEntry): View =
        LinearLayout(act).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(6), dp(2), dp(6))
            background = act.rippleBg(10)
            addView(ImageView(act).apply { setImageDrawable(app.iconCopy()) }, LinearLayout.LayoutParams(dp(34), dp(34)))
            addView(
                act.mkText(app.label, 10.5f).apply {
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) }
            )
            setOnClickListener { act.openApp(app, false) }
            setOnLongClickListener { act.showAppMenu(this, app); true }
        }

    // ------------------------------------------------------------ список

    private inner class ListAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val app = shown[position]
            val row = (convertView as? LinearLayout) ?: LinearLayout(act).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(5), dp(8), dp(5))
                background = act.rippleBg(8)
                addView(ImageView(act), LinearLayout.LayoutParams(dp(30), dp(30)))
                addView(
                    act.mkText("", 13.5f).apply {
                        isSingleLine = true
                        ellipsize = TextUtils.TruncateAt.END
                    },
                    LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(10) }
                )
            }
            (row.getChildAt(0) as ImageView).setImageDrawable(app.iconCopy())
            (row.getChildAt(1) as TextView).text = app.label
            return row
        }
    }
}
