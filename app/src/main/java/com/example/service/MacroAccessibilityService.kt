package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.data.AutoLaunchManager
import com.example.data.MacroStore
import com.example.model.MacroItem
import com.example.model.MacroStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

sealed class MacroRuntimeState {
    data object Idle : MacroRuntimeState()
    data class Recording(val tapCount: Int) : MacroRuntimeState()
    data class Playing(val macroName: String, val stepIndex: Int, val totalSteps: Int) : MacroRuntimeState()
}

class MacroAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var floatingBar: View? = null
    private var recordOverlay: View? = null
    private var pulseView: View? = null
    private var statusTextView: TextView? = null

    private val recordedSteps = mutableListOf<MacroStep>()
    private var lastTouchUpTimeMs: Long = 0L
    private var touchDownTimeMs: Long = 0L
    private var touchDownX: Float = 0f
    private var touchDownY: Float = 0f

    private var activeMacro: MacroItem? = null
    private var playRepeatDone: Int = 0
    private var playStepIndex: Int = 0
    private var totalDispatchedCount: Int = 0
    private var isStopped: Boolean = true
    private var screenOffReceiver: BroadcastReceiver? = null
    private var powerManager: PowerManager? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        _isServiceConnected.value = true
        registerScreenOffReceiver()
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF && !isStopped) {
                    stopAll()
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(receiver, filter)
            }
            screenOffReceiver = receiver
        }
    }

    private fun unregisterScreenOffReceiver() {
        screenOffReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenOffReceiver = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (powerManager?.isInteractive == false) return
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank()) {
                AutoLaunchManager.onForegroundPackageChanged(applicationContext, pkg)
            }
        }
    }

    override fun onInterrupt() {
        stopAll()
    }

    override fun onDestroy() {
        unregisterScreenOffReceiver()
        stopAll()
        _isServiceConnected.value = false
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun startRecording(macroName: String = "Nova Macro") {
        stopAll()
        recordedSteps.clear()
        lastTouchUpTimeMs = System.currentTimeMillis()
        isStopped = false
        _runtimeState.value = MacroRuntimeState.Recording(0)
        showFloatingBar(label = "● Gravando (0)", isRecording = true, macroName = macroName)
        showRecordOverlay(macroName)
    }

    fun finishRecordingAndSave(macroName: String) {
        removeRecordOverlay()
        removeFloatingBar()
        val stepsCopy = recordedSteps.toList()
        recordedSteps.clear()
        isStopped = true
        _runtimeState.value = MacroRuntimeState.Idle
        if (stepsCopy.isNotEmpty()) {
            val macro = MacroItem(
                id = UUID.randomUUID().toString(),
                name = macroName.ifBlank { "Macro" },
                repeatCount = 1,
                speed = 1.0f,
                steps = stepsCopy,
            )
            MacroStore.upsert(applicationContext, macro)
            Toast.makeText(
                applicationContext,
                "Macro salva (${stepsCopy.size} toques).",
                Toast.LENGTH_SHORT,
            ).show()
        } else {
            Toast.makeText(applicationContext, "Nenhum toque gravado.", Toast.LENGTH_SHORT).show()
        }
    }

    fun startPlayback(macro: MacroItem) {
        if (macro.steps.isEmpty()) {
            Toast.makeText(applicationContext, "Macro vazia.", Toast.LENGTH_SHORT).show()
            return
        }
        stopAll()
        activeMacro = macro
        playRepeatDone = 0
        playStepIndex = 0
        totalDispatchedCount = 0
        isStopped = false
        _runtimeState.value = MacroRuntimeState.Playing(macro.name, 0, macro.steps.size)
        showFloatingBar(label = "▶ ${macro.name}", isRecording = false, macroName = macro.name)
        scheduleNextStep()
    }

    fun stopAll() {
        isStopped = true
        handler.removeCallbacksAndMessages(null)
        activeMacro = null
        removeRecordOverlay()
        removePulseIndicator()
        removeFloatingBar()
        _runtimeState.value = MacroRuntimeState.Idle
    }

    private fun scheduleNextStep() {
        if (isStopped) return
        val macro = activeMacro ?: return
        if (totalDispatchedCount >= MacroStore.MAX_STEPS_PER_MACRO) {
            Toast.makeText(
                applicationContext,
                "Limite de segurança atingido (${MacroStore.MAX_STEPS_PER_MACRO} toques).",
                Toast.LENGTH_SHORT,
            ).show()
            stopAll()
            return
        }

        if (playStepIndex >= macro.steps.size) {
            playRepeatDone++
            val infinite = macro.repeatCount == 0
            if (!infinite && playRepeatDone >= macro.repeatCount) {
                Toast.makeText(applicationContext, "Macro concluída.", Toast.LENGTH_SHORT).show()
                stopAll()
                return
            }
            playStepIndex = 0
        }

        val step = macro.steps[playStepIndex]
        val speed = macro.speed.coerceIn(MacroStore.MIN_SPEED, MacroStore.MAX_SPEED)
        val scaledDelay = (step.delayMs / speed).toLong().coerceAtLeast(30L)
        val scaledDuration = (step.durationMs / speed).toLong().coerceIn(20L, 2_000L)

        _runtimeState.value = MacroRuntimeState.Playing(macro.name, playStepIndex + 1, macro.steps.size)
        statusTextView?.text = "▶ ${macro.name} (${playStepIndex + 1}/${macro.steps.size})"

        handler.postDelayed({
            if (isStopped) return@postDelayed
            dispatchTap(step.x, step.y, scaledDuration) { completed ->
                if (!completed) {
                    Toast.makeText(
                        applicationContext,
                        "Gesto cancelado pelo sistema. Macro interrompida.",
                        Toast.LENGTH_SHORT,
                    ).show()
                    stopAll()
                } else {
                    totalDispatchedCount++
                    playStepIndex++
                    scheduleNextStep()
                }
            }
        }, scaledDelay)
    }

    private fun dispatchTap(x: Float, y: Float, durationMs: Long, onResult: (Boolean) -> Unit) {
        showPulseIndicator(x, y)
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    onResult(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    onResult(false)
                }
            },
            handler,
        )
        if (!dispatched) onResult(false)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showRecordOverlay(macroName: String) {
        val wm = windowManager ?: return
        val overlay = View(this).apply {
            setBackgroundColor(Color.argb(28, 255, 109, 0))
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        touchDownTimeMs = System.currentTimeMillis()
                        touchDownX = event.rawX
                        touchDownY = event.rawY
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val upTime = System.currentTimeMillis()
                        val delayMs = (touchDownTimeMs - lastTouchUpTimeMs).coerceIn(50L, 15_000L)
                        val durationMs = (upTime - touchDownTimeMs).coerceIn(25L, 2_000L)
                        lastTouchUpTimeMs = upTime
                        if (recordedSteps.size < MacroStore.MAX_STEPS_PER_MACRO) {
                            recordedSteps.add(MacroStep(touchDownX, touchDownY, delayMs, durationMs))
                            _runtimeState.value = MacroRuntimeState.Recording(recordedSteps.size)
                            statusTextView?.text = "● Gravando (${recordedSteps.size})"
                            // Temporarily drop overlay touchability to forward the tap underneath
                            forwardTapUnderOverlay(touchDownX, touchDownY, durationMs)
                        } else {
                            finishRecordingAndSave(macroName)
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        runCatching {
            wm.addView(overlay, params)
            recordOverlay = overlay
        }
    }

    private fun forwardTapUnderOverlay(x: Float, y: Float, durationMs: Long) {
        val wm = windowManager ?: return
        val overlay = recordOverlay ?: return
        val lp = overlay.layoutParams as? WindowManager.LayoutParams ?: return
        lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        runCatching { wm.updateViewLayout(overlay, lp) }
        dispatchTap(x, y, durationMs) {
            handler.post {
                val cur = recordOverlay ?: return@post
                val curLp = cur.layoutParams as? WindowManager.LayoutParams ?: return@post
                curLp.flags = curLp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                runCatching { wm.updateViewLayout(cur, curLp) }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingBar(label: String, isRecording: Boolean, macroName: String) {
        removeFloatingBar()
        val wm = windowManager ?: return
        val density = resources.displayMetrics.density
        val padH = (14 * density).toInt()
        val padV = (10 * density).toInt()

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(padH, padV, padH, padV)
            background = GradientDrawable().apply {
                setColor(Color.argb(232, 18, 18, 22))
                cornerRadius = 24 * density
                setStroke((1.2f * density).toInt(), Color.parseColor("#FF6D00"))
            }
        }

        val handle = TextView(this).apply {
            text = "⋮⋮"
            setTextColor(Color.parseColor("#FF8F00"))
            textSize = 15f
            setPadding(0, 0, (10 * density).toInt(), 0)
        }
        val status = TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 0, (12 * density).toInt(), 0)
        }.also { statusTextView = it }

        val actionBtn = TextView(this).apply {
            text = if (isRecording) "Salvar" else "Parar"
            setTextColor(Color.parseColor("#FF6D00"))
            textSize = 13f
            setPadding((6 * density).toInt(), (4 * density).toInt(), (10 * density).toInt(), (4 * density).toInt())
            setOnClickListener {
                if (isRecording) finishRecordingAndSave(macroName) else stopAll()
            }
        }
        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.LTGRAY)
            textSize = 14f
            setPadding((6 * density).toInt(), (4 * density).toInt(), 0, (4 * density).toInt())
            setOnClickListener { stopAll() }
        }

        bar.addView(handle)
        bar.addView(status)
        bar.addView(actionBtn)
        bar.addView(closeBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (72 * density).toInt()
        }

        var dragStartX = 0
        var dragStartY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartX = params.x
                    dragStartY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = dragStartX + (event.rawX - touchStartX).toInt()
                    params.y = dragStartY + (event.rawY - touchStartY).toInt()
                    runCatching { wm.updateViewLayout(bar, params) }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(bar, params)
            floatingBar = bar
        }
    }

    private fun showPulseIndicator(x: Float, y: Float) {
        val wm = windowManager ?: return
        removePulseIndicator()
        val sizePx = (36 * resources.displayMetrics.density).toInt()
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(120, 255, 109, 0))
                setStroke((2 * resources.displayMetrics.density).toInt(), Color.parseColor("#FFFFA726"))
            }
        }
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = (x - sizePx / 2f).toInt()
            this.y = (y - sizePx / 2f).toInt()
        }
        runCatching {
            wm.addView(dot, params)
            pulseView = dot
        }
        handler.postDelayed({ removePulseIndicator() }, 240L)
    }

    private fun removeFloatingBar() {
        val wm = windowManager ?: return
        floatingBar?.let { runCatching { wm.removeView(it) } }
        floatingBar = null
        statusTextView = null
    }

    private fun removeRecordOverlay() {
        val wm = windowManager ?: return
        recordOverlay?.let { runCatching { wm.removeView(it) } }
        recordOverlay = null
    }

    private fun removePulseIndicator() {
        val wm = windowManager ?: return
        pulseView?.let { runCatching { wm.removeView(it) } }
        pulseView = null
    }

    companion object {
        @Volatile
        private var instance: MacroAccessibilityService? = null

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        private val _runtimeState = MutableStateFlow<MacroRuntimeState>(MacroRuntimeState.Idle)
        val runtimeState: StateFlow<MacroRuntimeState> = _runtimeState.asStateFlow()

        fun isEnabledInSettings(context: Context): Boolean {
            if (_isServiceConnected.value) return true
            return runCatching {
                val enabledServices = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                ) ?: return@runCatching false
                val target = "${context.packageName}/${MacroAccessibilityService::class.java.name}"
                enabledServices.contains(target, ignoreCase = true)
            }.getOrDefault(false)
        }

        fun requestStartRecording(macroName: String): Boolean {
            val svc = instance ?: return false
            svc.startRecording(macroName)
            return true
        }

        fun requestStartPlayback(macro: MacroItem): Boolean {
            val svc = instance ?: return false
            svc.startPlayback(macro)
            return true
        }

        fun requestStopAll() {
            instance?.stopAll()
        }
    }
}
