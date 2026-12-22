package cn.promptfloat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Prompt(
    val id: String,
    var category: String,
    var title: String,
    var note: String,
    var text: String,
    var amount: Int = 1,
    var common: Boolean = false
)

object PromptStore {
    private val defaultCategories = listOf("常用", "光照", "物理", "跳变", "其他")
    private const val PREFS = "prompt_store"
    private const val KEY = "prompts"
    private const val CATEGORIES_KEY = "categories"
    private val trailingNumber = Regex("(?<!\\S)[+-]?\\d+(?=\\s*$)")

    fun categories(context: Context): MutableList<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(CATEGORIES_KEY, null)
        if (raw == null) {
            saveCategories(context, defaultCategories)
            return defaultCategories.toMutableList()
        }
        return try {
            val saved = JSONArray(raw)
            val values = (0 until saved.length()).map { saved.optString(it).trim() }
                .filter { it.isNotEmpty() && it != "常用" }.distinct().toMutableList()
            mutableListOf("常用").apply { addAll(values) }
        } catch (_: Exception) {
            defaultCategories.toMutableList().also { saveCategories(context, it) }
        }
    }

    fun saveCategories(context: Context, categories: List<String>) {
        val normalized = JSONArray().put("常用")
        categories.map { it.trim() }.filter { it.isNotEmpty() && it != "常用" }.distinct()
            .forEach { normalized.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(CATEGORIES_KEY, normalized.toString()).apply()
    }

    fun all(context: Context): MutableList<Prompt> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw == null) return defaults().also { save(context, it) }
        val prompts = try {
            val json = JSONArray(raw)
            MutableList(json.length()) { i ->
                val p = json.getJSONObject(i)
                Prompt(p.getString("id"), p.getString("category"), p.getString("title"),
                    p.optString("note"), p.getString("text"), p.optInt("amount", 1),
                    p.optBoolean("common", p.getString("category") == "常用"))
            }
        } catch (_: Exception) { defaults().also { save(context, it) } }
        var changed = false
        physicalPrompts().forEach { builtIn ->
            val exists = prompts.any { it.id == builtIn.id || (it.category == builtIn.category && it.text == builtIn.text) }
            if (!exists) { prompts.add(builtIn); changed = true }
        }
        if (changed) save(context, prompts)
        return prompts
    }

    fun save(context: Context, prompts: List<Prompt>) {
        val json = JSONArray()
        prompts.forEach { p -> json.put(JSONObject().put("id", p.id).put("category", p.category)
            .put("title", p.title).put("note", p.note).put("text", p.text).put("amount", p.amount)
            .put("common", p.common || p.category == "常用")) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.toString()).apply()
    }

    fun exportJson(prompts: List<Prompt>): String {
        val entries = JSONArray()
        prompts.forEach { prompt ->
            entries.put(JSONObject()
                .put("id", prompt.id)
                .put("category", prompt.category)
                .put("title", prompt.title)
                .put("note", prompt.note)
                .put("text", prompt.text)
                .put("amount", prompt.amount)
                .put("common", prompt.common || prompt.category == "常用"))
        }
        return JSONObject().put("format", "prompt-float-library").put("version", 1).put("prompts", entries).toString(2)
    }

    fun importJson(context: Context, source: String): List<Prompt> {
        val trimmed = source.trim()
        val entries = if (trimmed.startsWith("[")) JSONArray(trimmed)
        else JSONObject(trimmed).optJSONArray("prompts")
            ?: throw IllegalArgumentException("文件中没有指令列表")
        return List(entries.length()) { index ->
            val item = entries.getJSONObject(index)
            val text = item.optString("text").trim()
            require(text.isNotEmpty()) { "第 ${index + 1} 条指令内容为空" }
            val note = item.optString("note").trim()
            val title = item.optString("title").ifBlank { note.ifBlank { text.take(24) } }
            val availableCategories = categories(context)
            val fallbackCategory = availableCategories.getOrElse(1) { "常用" }
            val category = item.optString("category").takeIf { it in availableCategories } ?: fallbackCategory
            Prompt(UUID.randomUUID().toString(), category, title, note, text,
                item.optInt("amount", 1).coerceIn(-9, 9), item.optBoolean("common", category == "常用"))
        }
    }

    fun inCategory(prompts: List<Prompt>, category: String): List<Prompt> =
        if (category == "常用") prompts.filter { it.common || it.category == "常用" }
        else prompts.filter { it.category == category }

    fun hasAdjustableValue(prompt: Prompt): Boolean =
        prompt.text.contains("{n}") || trailingNumber.containsMatchIn(prompt.text)

    fun render(prompt: Prompt): String {
        val value = prompt.amount.toString()
        return if (prompt.text.contains("{n}")) prompt.text.replace("{n}", value)
        else trailingNumber.replace(prompt.text, value)
    }

    private fun defaults() = mutableListOf(
        Prompt("227128f7-0ad7-40f7-b726-4ce42249e3e3", "常用", "显示坐标", "显示坐标", "slua.Do Module.GM:ToggleSetEditableClientPos()", 1, true),
        Prompt("115fb35b-a223-4576-b046-dd02fdbb1420", "其他", "加速时间", "加速时间", "GM.DFMSlomo 0", 1),
        Prompt("p16", "物理", "实心模式，0 是线框模式", "实心模式，0 是线框模式", "PhysXDrawing.Mode 1", 1, true),
        Prompt("p22", "物理", "对比客户端和服务端物理的差异", "对比客户端和服务端物理的差异", "PhysXDrawing.Diff 0", 0, true),
        Prompt("p15", "物理", "隐藏模型，只显示碰撞", "隐藏模型，只显示碰撞", "PhysXDrawing.Others 0", 0),
        Prompt("p19", "物理", "显示子弹碰撞，1 是角色碰撞，0 是两种一起显示", "显示子弹碰撞，1 是角色碰撞，0 是两种一起显示", "PhysXDrawing.Condition 2", 1),
        Prompt("p23", "物理", "隐藏当前选中的物体", "隐藏当前选中的物体", "PhysXDrawing.HideSelected", 1),
        Prompt("p24", "物理", "清除 HideSelected 隐藏的物体", "清除 HideSelected 隐藏的物体", "PhysXDrawing.ClearHidden", 1),
        Prompt("p17", "物理", "半透明，参数是不透明度", "半透明，参数是不透明度", "PhysXDrawing.Opacity 0.6", 1),
        Prompt("p18", "物理", "开启快照，单独在右上角渲染场景碰撞", "开启快照，单独在右上角渲染场景碰撞", "PhysXDrawing.Resolve 1", 1),
        Prompt("p20", "物理", "只显示服务端物理，0 是客户端", "只显示服务端物理，0 是客户端", "PhysXDrawing.Net 1", 1),
        Prompt("35126bce-484d-4f89-9329-81df35837e53", "跳变", "恢复 Cullscreen Size 默认", "恢复 Cullscreen Size 默认", "r.cullscreensizeratio 1", 1, true),
        Prompt("bee8de5b-2bc5-4b87-8126-60888107c947", "跳变", "低模高模之间跳变", "低模高模之间跳变", "r.Streaming.PoolSizeForMeshes 1000", 1000),
        Prompt("cffac9e8-8a83-4f75-8bb4-73b1d0e63fa7", "跳变", "植被跳变1", "植被跳变1", "openworld.foliage.forcelod 0", 0),
        Prompt("1ec880fe-7104-487e-bf91-68cf7090bbf7", "跳变", "阴影跳变", "阴影跳变", "r.Shadow.ScrollingCSMC.ForceGlobalRefresh", 1),
        Prompt("95a9a8ff-f7e4-4b2c-b5c0-f6cc7afeec44", "跳变", "植被跳变2", "植被跳变2", "foliage.forcelod 0", 0),
        Prompt("800a114e-820c-4497-8dbc-07bd1c19cceb", "光照", "切换六档画质", "切换六档画质", "perfgear.gm level6", 1),
        Prompt("feb6d388-19ea-43ed-9068-630e787da33a", "光照", "切换五档画质（真流畅、真标准）", "切换五档画质（真流畅、真标准）", "perfgear.enable_fake_param 0", 0),
        Prompt("p21", "物理", "PhysXDrawing.DoubleSided", "双面绘制，否则实心模式从反面看是透明的", "PhysXDrawing.DoubleSided 1", 1),
        Prompt("af90494e-f398-4983-989c-eb1341a04d50", "其他", "关闭马赛克", "关闭马赛克", "GMLocalCloseGlitch 1", 0),
        Prompt("449b9e9e-a802-429f-b88a-b8be0036dd61", "其他", "爆破gm", "爆破gm", "ImGui.ShowBombDefusalPanel", 1)
    )

    private fun physicalPrompts() = listOf(
        Prompt("p15", "物理", "隐藏模型，只显示碰撞", "隐藏模型，只显示碰撞", "PhysXDrawing.Others 0", 0),
        Prompt("p16", "物理", "实心模式，0 是线框模式", "实心模式，0 是线框模式", "PhysXDrawing.Mode 1", 1, true),
        Prompt("p17", "物理", "半透明，参数是不透明度", "半透明，参数是不透明度", "PhysXDrawing.Opacity 0.6", 1),
        Prompt("p18", "物理", "开启快照，单独在右上角渲染场景碰撞", "开启快照，单独在右上角渲染场景碰撞", "PhysXDrawing.Resolve 1", 1),
        Prompt("p19", "物理", "显示子弹碰撞，1 是角色碰撞，0 是两种一起显示", "显示子弹碰撞，1 是角色碰撞，0 是两种一起显示", "PhysXDrawing.Condition 2", 1),
        Prompt("p20", "物理", "只显示服务端物理，0 是客户端", "只显示服务端物理，0 是客户端", "PhysXDrawing.Net 1", 1),
        Prompt("p21", "物理", "PhysXDrawing.DoubleSided", "双面绘制，否则实心模式从反面看是透明的", "PhysXDrawing.DoubleSided 1", 1),
        Prompt("p22", "物理", "对比客户端和服务端物理的差异", "对比客户端和服务端物理的差异", "PhysXDrawing.Diff 0", 0, true),
        Prompt("p23", "物理", "隐藏当前选中的物体", "隐藏当前选中的物体", "PhysXDrawing.HideSelected", 1),
        Prompt("p24", "物理", "清除 HideSelected 隐藏的物体", "清除 HideSelected 隐藏的物体", "PhysXDrawing.ClearHidden", 1)
    )
}
