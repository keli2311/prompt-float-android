package cn.promptfloat

import android.app.*
import android.content.*
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.*
import android.widget.*
import android.content.ClipData

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private var handle: View? = null
    private var panel: View? = null
    private var category = "常用"
    private var expanded = false
    private var x = 18
    private var y = 260
    private var panelX: Int? = null
    private var panelY: Int? = null
    private var commandScroll: ScrollView? = null
    private val commandScrollPositions = mutableMapOf<String, Int>()

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(NOTIFICATION_ID, notification())
        if (handle == null) showHandle()
        return START_STICKY
    }
    override fun onDestroy() { remove(panel); remove(handle); panel = null; handle = null; super.onDestroy() }

    private fun params(width: Int, height: Int, gravity: Int = Gravity.TOP or Gravity.START) = WindowManager.LayoutParams(
        width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { this.gravity = gravity; x = this@FloatingService.x; y = this@FloatingService.y }

    private fun showHandle() {
        val bubble = TextView(this).apply {
            text = "✧"; textSize = 25f; gravity = Gravity.CENTER; setTextColor(0xe6ffffff.toInt())
            background = Ui.bg(0x66777777, 30f, 0x66ffffff); elevation = Ui.dp(this@FloatingService, 5).toFloat()
        }
        val lp = params(Ui.dp(this, 56), Ui.dp(this, 56))
        bubble.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean = when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; moved = false; true }
                MotionEvent.ACTION_MOVE -> { val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt(); if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > Ui.dp(this@FloatingService, 6)) moved = true; lp.x = ox + dx; lp.y = oy + dy; x = lp.x; y = lp.y; wm.updateViewLayout(bubble, lp); true }
                MotionEvent.ACTION_UP -> { if (!moved) togglePanel(); true }
                else -> true
            }
        })
        handle = bubble; wm.addView(bubble, lp)
    }

    private fun togglePanel() { if (panel != null) closePanel() else openPanel() }
    private fun closePanel() {
        val currentPanel = panel
        val currentParams = currentPanel?.layoutParams as? WindowManager.LayoutParams
        if (currentParams != null) {
            panelX = currentParams.x
            panelY = currentParams.y
        }
        commandScroll?.let { commandScrollPositions[category] = it.scrollY }
        commandScroll = null
        remove(currentPanel)
        panel = null
        expanded = false
    }

    private fun openPanel() {
        if (panel != null) return
        val categories = PromptStore.categories(this)
        if (category !in categories) category = categories.first()
        val panelRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(Ui.dp(this@FloatingService, 8), Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 8), Ui.dp(this@FloatingService, 10))
            background = Ui.gradient(Ui.dp(this@FloatingService, 28).toFloat()); elevation = Ui.dp(this@FloatingService, 16).toFloat()
            clipToOutline = true
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    val bubble = handle
                    val location = IntArray(2)
                    bubble?.getLocationOnScreen(location)
                    val tappedBubble = bubble != null && event.rawX >= location[0] && event.rawX < location[0] + bubble.width &&
                        event.rawY >= location[1] && event.rawY < location[1] + bubble.height
                    if (!tappedBubble) {
                        closePanel()
                        true
                    } else false
                } else false
            }
        }
        val dragArea = FrameLayout(this).apply {
            setOnTouchListener(object : View.OnTouchListener {
                var startX = 0f
                var startY = 0f
                var panelX = 0
                var panelY = 0

                override fun onTouch(view: View, event: MotionEvent): Boolean {
                    val windowParams = panelRoot.layoutParams as? WindowManager.LayoutParams ?: return false
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.rawX
                            startY = event.rawY
                            panelX = windowParams.x
                            panelY = windowParams.y
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val display = resources.displayMetrics
                            windowParams.x = (panelX + (event.rawX - startX).toInt()).coerceIn(0, (display.widthPixels - panelRoot.width).coerceAtLeast(0))
                            windowParams.y = (panelY + (event.rawY - startY).toInt()).coerceIn(0, (display.heightPixels - panelRoot.height).coerceAtLeast(0))
                            wm.updateViewLayout(panelRoot, windowParams)
                            return true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
                    }
                    return true
                }
            })
        }
        dragArea.addView(View(this).apply {
            background = Ui.bg(0xe6ffffff.toInt(), Ui.dp(this@FloatingService, 3).toFloat())
        }, FrameLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 4), Gravity.CENTER))
        panelRoot.addView(dragArea, LinearLayout.LayoutParams(-1, Ui.dp(this, 18)))
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; minimumHeight = Ui.dp(this@FloatingService, 30) }
        head.addView(View(this), LinearLayout.LayoutParams(0, Ui.dp(this, 30), 1f))
        head.addView(Ui.text(this, "⚙  管理", 11f, Ui.PURPLE, true).apply {
            gravity = Gravity.CENTER; setPadding(Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 7), Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 7))
            background = null
            setOnClickListener { startActivity(Intent(this@FloatingService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); closePanel() }
        }, LinearLayout.LayoutParams(-2, Ui.dp(this, 28)).apply { rightMargin = Ui.dp(this@FloatingService, 6) })
        head.addView(Ui.text(this, "×", 19f, Ui.MUTED, false).apply {
            gravity = Gravity.CENTER; background = Ui.bg(0x77ffffff, 14f, 0x33ffffff)
            setOnClickListener { closePanel() }
        }, LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)))
        panelRoot.addView(head)

        val tabs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val tabRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        categories.forEach { cat ->
            val tab = Ui.text(this, cat, 12f, if (cat == category) Color.WHITE else Ui.MUTED, true).apply {
                gravity = Gravity.CENTER; setPadding(Ui.dp(this@FloatingService, 12), Ui.dp(this@FloatingService, 8), Ui.dp(this@FloatingService, 12), Ui.dp(this@FloatingService, 8))
                background = if (cat == category) Ui.bg(Ui.PURPLE, 16f) else Ui.bg(0x88ffffff.toInt(), 16f)
                setOnClickListener { closePanel(); category = cat; openPanel() }
            }
            tabRow.addView(tab, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = Ui.dp(this@FloatingService, 5) })
        }
        tabs.addView(tabRow); panelRoot.addView(tabs)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        PromptStore.inCategory(PromptStore.all(this), category).forEach { prompt -> list.addView(promptCard(prompt)) }
        if (list.childCount == 0) list.addView(Ui.text(this, "这个分类还没有指令", 13f, Ui.MUTED).apply { gravity = Gravity.CENTER; setPadding(0, 40, 0, 40) })
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            background = Ui.bg(0x22ffffff, Ui.dp(this@FloatingService, 22).toFloat(), 0x33ffffff)
            setPadding(Ui.dp(this@FloatingService, 5), Ui.dp(this@FloatingService, 4), Ui.dp(this@FloatingService, 5), Ui.dp(this@FloatingService, 4))
            clipToOutline = true
            clipChildren = true
            clipToPadding = true
            addView(list)
        }
        commandScroll = scroll
        val savedScrollY = commandScrollPositions[category] ?: 0
        scroll.post { scroll.scrollTo(0, savedScrollY) }
        panelRoot.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = Ui.dp(this@FloatingService, 4) })
        val desiredWidth = Ui.dp(this, 320)
        val height = Ui.dp(this, 340)
        val display = resources.displayMetrics
        val bubbleSize = Ui.dp(this, 56)
        val gap = Ui.dp(this, 8)
        val rightSpace = (display.widthPixels - x - bubbleSize - gap - Ui.dp(this, 10)).coerceAtLeast(0)
        val leftSpace = (x - gap - Ui.dp(this, 10)).coerceAtLeast(0)
        val openRight = rightSpace >= leftSpace
        val availableWidth = if (openRight) rightSpace else leftSpace
        val width = desiredWidth.coerceAtMost(availableWidth)
        val lp = params(width, height.coerceAtMost(display.heightPixels - Ui.dp(this, 40)))
        lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        lp.x = if (openRight) x + bubbleSize + gap else x - lp.width - gap
        lp.x = lp.x.coerceIn(0, (display.widthPixels - lp.width).coerceAtLeast(0))
        val maxY = (display.heightPixels - lp.height).coerceAtLeast(0)
        lp.y = (y - (lp.height - bubbleSize) / 2).coerceIn(0, maxY)
        panelX?.let { lp.x = it.coerceIn(0, (display.widthPixels - lp.width).coerceAtLeast(0)) }
        panelY?.let { lp.y = it.coerceIn(0, maxY) }
        panel = panelRoot; wm.addView(panelRoot, lp); expanded = true
    }

    private fun promptCard(p: Prompt): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 9), Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 9))
            background = Ui.bg(0xdfffffff.toInt(), 17f, 0x55ffffff.toInt())
        }
        card.addView(Ui.text(this, if (p.note.isBlank()) "无" else p.note, 10.5f, Ui.MUTED).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        val contentLine = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, Ui.dp(this@FloatingService, 4), 0, 0) }
        val command = Ui.text(this, PromptStore.render(p), 11.5f, Ui.INK).apply { maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END; setOnClickListener { paste(p) } }
        contentLine.addView(command, LinearLayout.LayoutParams(0, -2, 1f))
        if (PromptStore.hasAdjustableValue(p)) {
            val adjust = Ui.text(this, signed(p.amount), 12f, Ui.PURPLE, true).apply {
                gravity = Gravity.CENTER; minWidth = Ui.dp(this@FloatingService, 38); setPadding(Ui.dp(this@FloatingService, 6), Ui.dp(this@FloatingService, 6), Ui.dp(this@FloatingService, 6), Ui.dp(this@FloatingService, 6)); background = Ui.bg(0xfff0efff.toInt(), 13f); setOnClickListener { chooseAmount(p, this) }
            }
            contentLine.addView(adjust)
        }
        card.addView(contentLine)
        card.setOnClickListener { paste(p) }
        return card.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { leftMargin = Ui.dp(this@FloatingService, 2); rightMargin = Ui.dp(this@FloatingService, 2); bottomMargin = Ui.dp(this@FloatingService, 6) } }
    }

    private fun signed(value: Int) = if (value > 0) "+$value" else value.toString()

    private fun chooseAmount(prompt: Prompt, anchor: View) {
        val pickerHeight = Ui.dp(this, 76)
        val pickerWidth = Ui.dp(this, 48)
        fun createWheel() = object : NumberPicker(this) {
            private val lineCover = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val dividerDistance = try {
                    NumberPicker::class.java.getDeclaredField("mSelectionDividersDistance").apply { isAccessible = true }.getInt(this).toFloat()
                } catch (_: Exception) {
                    height / 1.5f
                }
                val center = height / 2f
                val coverHalfHeight = Ui.dp(this@FloatingService, 2).toFloat()
                val dividerTop = center - dividerDistance / 2f
                val dividerBottom = center + dividerDistance / 2f
                canvas.drawRect(0f, dividerTop - coverHalfHeight, width.toFloat(), dividerTop + coverHalfHeight, lineCover)
                canvas.drawRect(0f, dividerBottom - coverHalfHeight, width.toFloat(), dividerBottom + coverHalfHeight, lineCover)
            }
        }
        val sign = createWheel().apply {
            minValue = 0; maxValue = 1; displayedValues = arrayOf("+", "−"); wrapSelectorWheel = false
            value = if (prompt.amount < 0) 1 else 0
            layoutParams = LinearLayout.LayoutParams(pickerWidth, pickerHeight)
        }
        val digit = createWheel().apply {
            minValue = 0; maxValue = 9; wrapSelectorWheel = true
            value = kotlin.math.abs(prompt.amount).coerceIn(0, 9)
            layoutParams = LinearLayout.LayoutParams(pickerWidth, pickerHeight)
        }
        listOf(sign, digit).forEach { picker ->
            try {
                NumberPicker::class.java.getDeclaredField("mSelectionDivider").apply {
                    isAccessible = true
                    set(picker, null)
                }
                NumberPicker::class.java.getDeclaredField("mSelectionDividerHeight").apply {
                    isAccessible = true
                    setInt(picker, 0)
                }
            } catch (_: Exception) { }
            picker.invalidate()
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(this@FloatingService, 12), Ui.dp(this@FloatingService, 8), Ui.dp(this@FloatingService, 12), Ui.dp(this@FloatingService, 6))
        }
        val wheels = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        fun divider() = View(this).apply {
            background = Ui.bg(0x337169e8, Ui.dp(this@FloatingService, 1).toFloat())
        }
        wheels.addView(divider(), LinearLayout.LayoutParams(Ui.dp(this, 1), Ui.dp(this, 38)))
        wheels.addView(sign)
        wheels.addView(divider(), LinearLayout.LayoutParams(Ui.dp(this, 1), Ui.dp(this, 38)))
        wheels.addView(digit)
        wheels.addView(divider(), LinearLayout.LayoutParams(Ui.dp(this, 1), Ui.dp(this, 38)))
        content.addView(wheels)

        lateinit var dialog: Dialog
        val actions = LinearLayout(this).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, Ui.dp(this@FloatingService, 3), 0, 0)
        }
        val cancel = Ui.text(this, "取消", 13f, Ui.MUTED, true).apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 8), Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 8))
            setOnClickListener { dialog.dismiss() }
        }
        val confirm = Ui.text(this, "确定", 13f, Ui.PURPLE, true).apply {
            gravity = Gravity.CENTER
            setPadding(Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 8), Ui.dp(this@FloatingService, 10), Ui.dp(this@FloatingService, 8))
        }
        actions.addView(cancel)
        actions.addView(confirm)
        content.addView(actions)

        dialog = Dialog(this)
        confirm.setOnClickListener {
            val current = PromptStore.all(this)
            val stored = current.find { it.id == prompt.id }
            if (stored != null) {
                stored.amount = digit.value * if (sign.value == 1) -1 else 1
                PromptStore.save(this, current)
                prompt.amount = stored.amount
                (anchor as? TextView)?.text = signed(stored.amount)
                val contentLine = anchor.parent as? LinearLayout
                val command = contentLine?.getChildAt(0) as? TextView
                command?.text = PromptStore.render(stored)
            }
            dialog.dismiss()
        }
        content.background = Ui.bg(Color.WHITE, Ui.dp(this, 18).toFloat(), Ui.LINE)
        dialog.setContentView(content)
        dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setDimAmount(0.12f)
        dialog.setOnShowListener {
            val width = Ui.dp(this, 158)
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.window?.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            val location = IntArray(2)
            anchor.getLocationOnScreen(location)
            val display = resources.displayMetrics
            val estimatedHeight = Ui.dp(this, 126)
            val x = (location[0] + anchor.width - width).coerceIn(0, (display.widthPixels - width).coerceAtLeast(0))
            val y = if (location[1] >= estimatedHeight + Ui.dp(this, 8)) location[1] - estimatedHeight
            else (location[1] + anchor.height).coerceAtMost((display.heightPixels - estimatedHeight).coerceAtLeast(0))
            dialog.window?.attributes = dialog.window?.attributes?.apply {
                gravity = Gravity.TOP or Gravity.START
                this.x = x
                this.y = y
            }
        }
        dialog.show()
    }

    private fun paste(prompt: Prompt) {
        val content = PromptStore.render(prompt)
        (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(ClipData.newPlainText(prompt.title, content))
        val service = PasteAccessibilityService.active
        if (service == null) Toast.makeText(this, "已复制指令；启用无障碍服务后可自动粘贴", Toast.LENGTH_SHORT).show()
        else service.pasteToFocusedInput()
    }

    private fun remove(view: View?) { if (view != null) try { wm.removeView(view) } catch (_: Exception) { } }

    private fun notification(): android.app.Notification {
        val channelId = "floating_panel"
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "指令悬浮按钮", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        val stop = PendingIntent.getService(this, 1, Intent(this, FloatingService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (android.os.Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId) else Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_menu_edit).setContentTitle("指令浮窗正在运行")
            .setContentText("点按屏幕上的悬浮按钮打开指令库").setContentIntent(open).setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "关闭悬浮按钮", stop).build()
    }

    companion object { private const val NOTIFICATION_ID = 101; private const val ACTION_STOP = "cn.promptfloat.STOP_FLOATING" }
}
