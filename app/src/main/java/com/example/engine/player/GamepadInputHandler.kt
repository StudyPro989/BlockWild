package com.example.engine.player

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.sign

data class GamepadAxesState(
    val moveForward: Float = 0f,
    val moveStrafe: Float = 0f,
    val lookYaw: Float = 0f,
    val lookPitch: Float = 0f,
    val breakHeld: Boolean = false,
    val placeHeld: Boolean = false
)

interface ConsoleControllerActions {
    fun onPrimaryActionTap()
    fun onFireChanged(held: Boolean) {}
    fun onJumpChanged(held: Boolean)
    fun onBreakChanged(held: Boolean)
    fun onSneakToggle()
    fun onHotbarStep(delta: Int)
    fun onHotbarSelect(slot: Int)
    fun onOpenInventory()
    fun onOpenCrafting()
    fun onToggleCamera()
    fun onToggleFlight()
    fun onPauseOrBack()
}

class GamepadInputHandler(
    private val stickDeadzone: Float = 0.16f,
    private val triggerThreshold: Float = 0.35f
) {
    private var lastAxes = GamepadAxesState()
    private var lastHatX = 0
    private var lastHatY = 0
    private var keyMoveW = false
    private var keyMoveS = false
    private var keyMoveA = false
    private var keyMoveD = false

    fun currentAxes(): GamepadAxesState = lastAxes

    fun reset() {
        lastAxes = GamepadAxesState()
        lastHatX = 0
        lastHatY = 0
        keyMoveW = false
        keyMoveS = false
        keyMoveA = false
        keyMoveD = false
    }

    fun handleMotionEvent(
        event: MotionEvent,
        isGameplayActive: Boolean,
        actions: ConsoleControllerActions
    ): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick || event.action != MotionEvent.ACTION_MOVE) return false

        if (!isGameplayActive) {
            if (lastAxes != GamepadAxesState()) {
                lastAxes = GamepadAxesState()
            }
            return false
        }

        val device = event.device
        val rawMoveX = centeredAxis(event, device, MotionEvent.AXIS_X)
        val rawMoveY = centeredAxis(event, device, MotionEvent.AXIS_Y)

        var rawLookX = centeredAxis(event, device, MotionEvent.AXIS_Z)
        var rawLookY = centeredAxis(event, device, MotionEvent.AXIS_RZ)
        if (abs(rawLookX) < 0.01f && abs(rawLookY) < 0.01f) {
            val rx = centeredAxis(event, device, MotionEvent.AXIS_RX)
            val ry = centeredAxis(event, device, MotionEvent.AXIS_RY)
            if (abs(rx) > 0.01f || abs(ry) > 0.01f) {
                rawLookX = rx
                rawLookY = ry
            }
        }

        val lTrigger = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        val rTrigger = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )

        val hatX = when {
            event.getAxisValue(MotionEvent.AXIS_HAT_X) <= -0.5f -> -1
            event.getAxisValue(MotionEvent.AXIS_HAT_X) >= 0.5f -> 1
            else -> 0
        }
        val hatY = when {
            event.getAxisValue(MotionEvent.AXIS_HAT_Y) <= -0.5f -> -1
            event.getAxisValue(MotionEvent.AXIS_HAT_Y) >= 0.5f -> 1
            else -> 0
        }

        if (hatX != lastHatX) {
            if (hatX == -1) actions.onHotbarStep(-1)
            if (hatX == 1) actions.onHotbarStep(1)
            lastHatX = hatX
        }
        if (hatY != lastHatY) {
            if (hatY == -1) actions.onToggleCamera()
            if (hatY == 1) actions.onSneakToggle()
            lastHatY = hatY
        }

        val breakHeld = lTrigger >= triggerThreshold
        val placeHeld = rTrigger >= triggerThreshold
        if (breakHeld != lastAxes.breakHeld) {
            actions.onBreakChanged(breakHeld)
        }
        if (placeHeld != lastAxes.placeHeld) {
            actions.onFireChanged(placeHeld)
        }
        if (placeHeld && !lastAxes.placeHeld) {
            actions.onPrimaryActionTap()
        }

        val moveStrafe = applyDeadzone(rawMoveX, stickDeadzone)
        val moveForward = -applyDeadzone(rawMoveY, stickDeadzone)
        val lookYaw = applyLookCurve(applyDeadzone(rawLookX, stickDeadzone))
        val lookPitch = applyLookCurve(applyDeadzone(rawLookY, stickDeadzone))

        lastAxes = GamepadAxesState(
            moveForward = moveForward,
            moveStrafe = moveStrafe,
            lookYaw = lookYaw,
            lookPitch = lookPitch,
            breakHeld = breakHeld,
            placeHeld = placeHeld
        )
        return true
    }

    fun handleKeyEvent(
        event: KeyEvent,
        isGameplayActive: Boolean,
        actions: ConsoleControllerActions
    ): Boolean {
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return false
        return handleKeyCode(event.keyCode, isDown, event.repeatCount, isGameplayActive, actions)
    }

    fun handleKeyCode(
        code: Int,
        isDown: Boolean,
        repeatCount: Int,
        isGameplayActive: Boolean,
        actions: ConsoleControllerActions
    ): Boolean {

        // Always allow Start/Menu/Escape and controller B to dismiss overlays or pause
        if (isDown && repeatCount == 0) {
            when (code) {
                KeyEvent.KEYCODE_BUTTON_START,
                KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_ESCAPE -> {
                    actions.onPauseOrBack()
                    return true
                }
                KeyEvent.KEYCODE_BUTTON_B -> {
                    if (!isGameplayActive) {
                        actions.onPauseOrBack()
                        return true
                    }
                }
            }
        }

        if (!isGameplayActive) {
            // Let Compose focus engine handle D-pad, Left Stick, and A/Enter navigation in menus
            return false
        }

        when (code) {
            // Gamepad Jump (A / Cross) & Space
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_SPACE -> {
                actions.onJumpChanged(isDown)
                return true
            }
            // Gamepad Triggers as digital keys (some controllers emit L2/R2 as key events)
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                actions.onBreakChanged(isDown)
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                actions.onFireChanged(isDown)
                if (isDown && repeatCount == 0) actions.onPrimaryActionTap()
                return true
            }
            // WASD / Keyboard movement fallback for Play Games PC / console keyboards
            KeyEvent.KEYCODE_W -> {
                keyMoveW = isDown
                updateKeyboardMoveAxes()
                return true
            }
            KeyEvent.KEYCODE_S -> {
                keyMoveS = isDown
                updateKeyboardMoveAxes()
                return true
            }
            KeyEvent.KEYCODE_A -> {
                keyMoveA = isDown
                updateKeyboardMoveAxes()
                return true
            }
            KeyEvent.KEYCODE_D -> {
                keyMoveD = isDown
                updateKeyboardMoveAxes()
                return true
            }
            KeyEvent.KEYCODE_SHIFT_LEFT,
            KeyEvent.KEYCODE_SHIFT_RIGHT -> {
                if (isDown && repeatCount == 0) actions.onSneakToggle()
                return true
            }
        }

        if (!isDown || repeatCount > 0) return false

        return when (code) {
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_THUMBL -> {
                actions.onSneakToggle()
                true
            }
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_C -> {
                actions.onOpenCrafting()
                true
            }
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_E -> {
                actions.onOpenInventory()
                true
            }
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                actions.onHotbarStep(-1)
                true
            }
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                actions.onHotbarStep(1)
                true
            }
            KeyEvent.KEYCODE_BUTTON_THUMBR,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_V -> {
                actions.onToggleCamera()
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                actions.onSneakToggle()
                true
            }
            KeyEvent.KEYCODE_F -> {
                actions.onToggleFlight()
                true
            }
            KeyEvent.KEYCODE_Q,
            KeyEvent.KEYCODE_ENTER -> {
                actions.onPrimaryActionTap()
                true
            }
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> {
                actions.onHotbarSelect(code - KeyEvent.KEYCODE_1)
                true
            }
            else -> false
        }
    }

    private fun updateKeyboardMoveAxes() {
        val fwd = (if (keyMoveW) 1f else 0f) - (if (keyMoveS) 1f else 0f)
        val strafe = (if (keyMoveD) 1f else 0f) - (if (keyMoveA) 1f else 0f)
        lastAxes = lastAxes.copy(moveForward = fwd, moveStrafe = strafe)
    }

    private fun centeredAxis(event: MotionEvent, device: InputDevice?, axis: Int): Float {
        val value = event.getAxisValue(axis)
        val range = device?.getMotionRange(axis, event.source)
        val flat = range?.flat ?: 0f
        return if (abs(value) <= flat) 0f else value
    }

    companion object {
        fun applyDeadzone(value: Float, deadzone: Float = 0.16f): Float {
            val mag = abs(value)
            if (mag <= deadzone) return 0f
            val normalized = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
            return sign(value) * normalized
        }

        fun applyLookCurve(normalized: Float): Float {
            val mag = abs(normalized)
            return sign(normalized) * (mag * (0.35f + 0.65f * mag))
        }

        fun hasConnectedGamepad(context: Context): Boolean {
            val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return false
            return im.inputDeviceIds.any { id ->
                isGamepadDevice(im.getInputDevice(id))
            }
        }

        fun isGamepadDevice(device: InputDevice?): Boolean {
            if (device == null) return false
            val sources = device.sources
            return (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        }
    }
}
