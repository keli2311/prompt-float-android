package cn.promptfloat

import android.app.*
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.UUID

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private var managing = false
    private var managerScrollY = 0
    private var pageScroll: ScrollView? = null
    private val prompts get() = PromptStore.all(this)

    companion object {
        private const val REQUEST_IMPORT = 4101
        private const val REQUEST_EXPORT = 4102
    }

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); showHome() }

    @Deprecated("Uses the system document picker")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQUEST_IMPORT -> importPrompts(uri)
            REQUEST_EXPORT -> exportPrompts(uri)
        }
    }

    private fun base(title: String, subtitle: String): LinearLayout {
        if (pageScroll == null) {
            root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(Ui.dp(this@MainActivity, 22), Ui.dp(this@MainActivity, 26), Ui.dp(this@MainActivity, 22), Ui.dp(this@MainActivity, 18))
                setBackgroundColor(0xfff6f5fa.toInt())
            }
            pageScroll = ScrollView(this).apply {
                addView(root)
                setOnScrollChangeListener { _, _, scrollY, _, _ -> if (managing) managerScrollY = scrollY }
            }
            setContentView(pageScroll)
        } else {
            root.removeAllViews()
            root.setPadding(Ui.dp(this, 22), Ui.dp(this, 26), Ui.dp(this, 22), Ui.dp(this, 18))
            root.setBackgroundColor(0xfff6f5fa.toInt())
            pageScroll?.scrollTo(0, if (managing) managerScrollY else 0)
        }
        root.addView(Ui.text(this, if (managing) "‹    $title" else title, 27f, Ui.INK, true).apply {
            if (managing) setOnClickListener { managing = false; showHome() }
        })
        root.addView(Ui.text(this, subtitle, 14f, Ui.MUTED).apply { setPadding(0, Ui.dp(this@MainActivity, 8), 0, Ui.dp(this@MainActivity, 20)) })
        return root
    }

    private fun showHome() {
        managing = false
        managerScrollY = 0
        base("指令浮窗", "把常用指令放在手边，随时一键输入")
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(Ui.dp(this@MainActivity, 20), Ui.dp(this@MainActivity, 20), Ui.dp(this@MainActivity, 20), Ui.dp(this@MainActivity, 20)); background = Ui.gradient(28f)
        }
        hero.addView(Ui.text(this, "✧  Prompt Float", 13f, Ui.PURPLE, true))
        hero.addView(Ui.text(this, "让灵感，\n触手可及。", 29f, Ui.INK, true).apply { setPadding(0, Ui.dp(this@MainActivity, 13), 0, Ui.dp(this@MainActivity, 16)) })
        hero.addView(Ui.text(this, "半透明悬浮面板 · 五类指令 · 快捷数值", 13f, Ui.MUTED))
        val launch = Ui.button(this, "开启悬浮按钮", true).apply {
            textSize = 17f
            minHeight = Ui.dp(this@MainActivity, 64)
            setPadding(Ui.dp(this@MainActivity, 20), Ui.dp(this@MainActivity, 16), Ui.dp(this@MainActivity, 20), Ui.dp(this@MainActivity, 16))
            setOnClickListener { startFloating() }
        }
        hero.addView(launch, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@MainActivity, 20) })
        root.addView(hero)
        section("快速设置")
        row("① 允许显示在其他应用上层", "点击前往系统授权") { if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) else Toast.makeText(this, "悬浮窗权限已开启", Toast.LENGTH_SHORT).show() }
        row("② 启用无障碍一键粘贴", "在已安装的服务中开启「指令浮窗」") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        section("你的指令库")
        row("管理指令", "${prompts.size} 条 · 自由编辑与排序") { managing = true; showManager() }
        root.addView(Ui.text(this, "点按指令即可复制并粘贴到当前输入框。含 {n} 的数值会按每条指令记住的快捷值替换。", 12f, Ui.MUTED).apply { setPadding(Ui.dp(this@MainActivity, 2), Ui.dp(this@MainActivity, 20), Ui.dp(this@MainActivity, 2), 0) })
    }

    private fun section(label: String) { root.addView(Ui.text(this, label, 17f, Ui.INK, true).apply { setPadding(2, Ui.dp(this@MainActivity, 23), 0, Ui.dp(this@MainActivity, 10)) }) }
    private fun row(title: String, sub: String, action: () -> Unit) {
        val item = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(Ui.dp(this@MainActivity, 15), Ui.dp(this@MainActivity, 14), Ui.dp(this@MainActivity, 15), Ui.dp(this@MainActivity, 14)); background = Ui.bg(Color.WHITE, 18f, Ui.LINE); isClickable = true; setOnClickListener { action() } }
        item.addView(Ui.text(this, title, 15f, Ui.INK, true)); item.addView(Ui.text(this, sub, 12f, Ui.MUTED).apply { setPadding(0, Ui.dp(this@MainActivity, 5), 0, 0) })
        root.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(this@MainActivity, 8) })
    }

    private fun startFloating() {
        if (!Settings.canDrawOverlays(this)) { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); Toast.makeText(this, "请先允许显示在其他应用上层，再返回点按", Toast.LENGTH_LONG).show(); return }
        startService(Intent(this, FloatingService::class.java)); Toast.makeText(this, "悬浮按钮已开启", Toast.LENGTH_SHORT).show()
    }

    private fun showManager() {
        base("管理指令", "编辑内容、补充说明，也可以调整顺序")
        Ui.button(this, "＋  新建指令", true).apply { setOnClickListener { editPrompt(null) } }.also { root.addView(it) }
        val fileActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fileActions.addView(Ui.button(this, "导入文件").apply { setOnClickListener { chooseImportFile() } }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = Ui.dp(this@MainActivity, 6) })
        fileActions.addView(Ui.button(this, "导出文件").apply { setOnClickListener { chooseExportFile() } }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = Ui.dp(this@MainActivity, 6) })
        root.addView(fileActions, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@MainActivity, 8) })
        Ui.button(this, "＋  新建类别").apply { setOnClickListener { editCategory(null) } }
            .also { root.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@MainActivity, 8) }) }
        PromptStore.categories(this).forEach { category ->
            val items = PromptStore.inCategory(prompts, category)
            if (items.isNotEmpty() || category != "常用") {
                categoryHeader(category)
                items.forEach { p ->
                    val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(Ui.dp(this@MainActivity, 14), Ui.dp(this@MainActivity, 12), Ui.dp(this@MainActivity, 14), Ui.dp(this@MainActivity, 10)); background = Ui.bg(Color.WHITE, 18f, Ui.LINE) }
                    val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                    top.addView(Ui.text(this, if (p.note.isBlank()) "无" else p.note, 13f, Ui.INK, true), LinearLayout.LayoutParams(0, -2, 1f))
                    listOf("↑", "↓", "编辑", "删除").forEach { label ->
                        val action = Ui.text(this, label, 13f, if (label == "删除") 0xffd35d6e.toInt() else Ui.PURPLE, true).apply { gravity = Gravity.CENTER; setPadding(Ui.dp(this@MainActivity, 7), Ui.dp(this@MainActivity, 8), Ui.dp(this@MainActivity, 7), Ui.dp(this@MainActivity, 8)); setOnClickListener { when (label) { "编辑" -> editPrompt(p); "删除" -> { val current = prompts; current.removeAll { it.id == p.id }; PromptStore.save(this@MainActivity, current); showManager() }; else -> movePrompt(p, category, label == "↑") } } }
                        top.addView(action)
                    }
                    card.addView(top)
                    card.addView(Ui.text(this, p.text, 12f, 0xff555569.toInt(), false).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, Ui.dp(this@MainActivity, 5), 0, 0) })
                    root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(this@MainActivity, 7) })
                }
            }
        }
        root.post { pageScroll?.scrollTo(0, managerScrollY) }
    }

    private fun categoryHeader(category: String) {
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(2, Ui.dp(this@MainActivity, 23), 0, Ui.dp(this@MainActivity, 10))
        }
        header.addView(Ui.text(this, category, 17f, Ui.INK, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (category != "常用") {
            header.addView(Ui.text(this, "编辑", 12f, Ui.PURPLE, true).apply {
                setPadding(Ui.dp(this@MainActivity, 8), Ui.dp(this@MainActivity, 7), Ui.dp(this@MainActivity, 8), Ui.dp(this@MainActivity, 7))
                setOnClickListener { editCategory(category) }
            })
            header.addView(Ui.text(this, "删除", 12f, 0xffd35d6e.toInt(), true).apply {
                setPadding(Ui.dp(this@MainActivity, 8), Ui.dp(this@MainActivity, 7), Ui.dp(this@MainActivity, 8), Ui.dp(this@MainActivity, 7))
                setOnClickListener { deleteCategory(category) }
            })
        }
        root.addView(header)
    }

    private fun editCategory(existing: String?) {
        val input = EditText(this).apply {
            hint = "类别名称"
            setSingleLine(true)
            textSize = 15f
            setText(existing.orEmpty())
            setPadding(Ui.dp(this@MainActivity, 14), Ui.dp(this@MainActivity, 12), Ui.dp(this@MainActivity, 14), Ui.dp(this@MainActivity, 12))
            background = Ui.bg(0xfff3f2f9.toInt(), Ui.dp(this@MainActivity, 14).toFloat(), Ui.LINE)
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(this@MainActivity, 22), Ui.dp(this@MainActivity, 8), Ui.dp(this@MainActivity, 22), Ui.dp(this@MainActivity, 4))
            addView(input)
        }
        val dialog = AlertDialog.Builder(this).setTitle(if (existing == null) "新建类别" else "编辑类别")
            .setView(form).setNegativeButton("取消", null).setPositiveButton("保存", null).create()
        dialog.setOnShowListener {
            styleDialog(dialog)
            dialog.getButton(-1).setOnClickListener {
                val name = input.text.toString().trim()
                val categories = PromptStore.categories(this)
                if (name.isBlank() || name == "常用") {
                    Toast.makeText(this, "请输入有效类别名称，常用为固定类别", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (categories.any { it == name && it != existing }) {
                    Toast.makeText(this, "类别名称已存在", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (existing == null) categories.add(name)
                else {
                    val index = categories.indexOf(existing)
                    if (index >= 0) categories[index] = name
                    prompts.filter { it.category == existing }.forEach { it.category = name }
                    PromptStore.save(this, prompts)
                }
                PromptStore.saveCategories(this, categories)
                dialog.dismiss()
                showManager()
            }
        }
        dialog.show()
    }

    private fun deleteCategory(category: String) {
        if (category == "常用") return
        val destination = if (category == "其他") "常用" else "其他"
        val moving = prompts.filter { it.category == category }
        val message = if (moving.isEmpty()) "确定删除类别“$category”吗？"
        else "删除后，${moving.size} 条指令将移至“$destination”。"
        val dialog = AlertDialog.Builder(this).setTitle("删除类别").setMessage(message)
            .setNegativeButton("取消", null).setPositiveButton("删除", null).create()
        dialog.setOnShowListener {
            styleDialog(dialog)
            dialog.getButton(-1).setTextColor(0xffd35d6e.toInt())
            dialog.getButton(-1).setOnClickListener {
                val categories = PromptStore.categories(this).apply { remove(category) }
                moving.forEach {
                    it.category = destination
                    if (destination == "常用") it.common = true
                }
                PromptStore.saveCategories(this, categories)
                PromptStore.save(this, prompts)
                dialog.dismiss()
                showManager()
            }
        }
        dialog.show()
    }

    private fun styleDialog(dialog: AlertDialog) {
        dialog.window?.setBackgroundDrawable(Ui.bg(Color.WHITE, Ui.dp(this, 24).toFloat(), Ui.LINE))
        dialog.getButton(-1)?.apply { setTextColor(Ui.PURPLE); isAllCaps = false }
        dialog.getButton(-2)?.apply { setTextColor(Ui.MUTED); isAllCaps = false }
    }

    private fun chooseImportFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        startActivityForResult(intent, REQUEST_IMPORT)
    }

    private fun chooseExportFile() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "指令库.json")
        }
        startActivityForResult(intent, REQUEST_EXPORT)
    }

    private fun importPrompts(uri: Uri) {
        try {
            val source = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: throw IllegalStateException("无法读取所选文件")
            val imported = PromptStore.importJson(this, source)
            val current = prompts
            val added = imported.filter { incoming ->
                current.none { existing -> samePrompt(existing, incoming) }
            }.distinctBy { promptKey(it) }
            current.addAll(added)
            if (added.isNotEmpty()) PromptStore.save(this, current)
            Toast.makeText(this, "导入 ${added.size} 条，跳过 ${imported.size - added.size} 条重复指令", Toast.LENGTH_LONG).show()
            showManager()
        } catch (error: Exception) {
            Toast.makeText(this, "导入失败：${error.message ?: "文件格式不正确"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun exportPrompts(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(PromptStore.exportJson(prompts))
            } ?: throw IllegalStateException("无法写入所选位置")
            Toast.makeText(this, "已导出 ${prompts.size} 条指令", Toast.LENGTH_SHORT).show()
        } catch (error: Exception) {
            Toast.makeText(this, "导出失败：${error.message ?: "无法写入文件"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun samePrompt(first: Prompt, second: Prompt): Boolean = promptKey(first) == promptKey(second)

    private fun promptKey(prompt: Prompt): String =
        "${prompt.category}\u0000${prompt.note.trim()}\u0000${prompt.text.trim()}"

    private fun movePrompt(p: Prompt, category: String, up: Boolean) {
        val current = prompts
        val visible = PromptStore.inCategory(current, category)
        val visibleIndex = visible.indexOfFirst { it.id == p.id }
        val targetVisibleIndex = if (up) visibleIndex - 1 else visibleIndex + 1
        if (visibleIndex < 0 || targetVisibleIndex !in visible.indices) return
        val firstIndex = current.indexOfFirst { it.id == visible[visibleIndex].id }
        val secondIndex = current.indexOfFirst { it.id == visible[targetVisibleIndex].id }
        if (firstIndex >= 0 && secondIndex >= 0) {
            val tmp = current[firstIndex]; current[firstIndex] = current[secondIndex]; current[secondIndex] = tmp
            PromptStore.save(this, current); showManager()
        }
    }

    private fun editPrompt(existing: Prompt?) {
        val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(Ui.dp(this@MainActivity, 22), Ui.dp(this@MainActivity, 8), Ui.dp(this@MainActivity, 22), 0) }
        fun input(hint: String, value: String) = EditText(this).apply { this.hint = hint; setText(value); textSize = 14f; setSingleLine(true) }
        val note = input("注释（留空显示“无”）", existing?.note.orEmpty())
        val text = input("指令代码，可用 {n} 表示数值", existing?.text.orEmpty())
        val categories = PromptStore.categories(this)
        val category = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, categories)
            setSelection((existing?.category?.let { categories.indexOf(it) } ?: 0).coerceAtLeast(0))
            background = Ui.bg(0xfff3f2f9.toInt(), Ui.dp(this@MainActivity, 14).toFloat(), Ui.LINE)
            setPadding(Ui.dp(this@MainActivity, 12), 0, Ui.dp(this@MainActivity, 12), 0)
        }
        val common = CheckBox(this).apply {
            this.text = "设为常用"
            isChecked = existing?.let { it.common || it.category == "常用" } ?: false
            setTextColor(Ui.INK)
            textSize = 14f
        }
        listOf(note, text).forEach {
            it.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 14), Ui.dp(this, 11))
            it.background = Ui.bg(0xfff3f2f9.toInt(), Ui.dp(this, 14).toFloat(), Ui.LINE)
        }
        form.addView(category)
        form.addView(note, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@MainActivity, 10) })
        form.addView(text, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@MainActivity, 8) })
        form.addView(common, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@MainActivity, 4) })
        val dialog = AlertDialog.Builder(this).setTitle(if (existing == null) "新建指令" else "编辑指令").setView(form)
            .setNegativeButton("取消", null).setPositiveButton("保存", null).create()
        dialog.setOnShowListener {
            styleDialog(dialog)
            dialog.getButton(-1).setOnClickListener {
                    if (text.text.isNullOrBlank()) { Toast.makeText(this@MainActivity, "指令代码不能为空", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                    val current = prompts
                    val noteValue = note.text.toString().trim()
                    val codeValue = text.text.toString().trim()
                    val displayName = noteValue.ifBlank { codeValue.take(24) }
                    val selectedCategory = category.selectedItem.toString()
                    val isCommon = common.isChecked || selectedCategory == "常用"
                    if (existing == null) current.add(Prompt(UUID.randomUUID().toString(), selectedCategory, displayName, noteValue, codeValue, common = isCommon))
                    else current.find { it.id == existing.id }?.apply { this.category = selectedCategory; title = displayName; this.note = noteValue; this.text = codeValue; this.common = isCommon }
                    PromptStore.save(this@MainActivity, current); dialog.dismiss(); showManager()
            }
        }
        dialog.show()
    }
}
