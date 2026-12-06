package dev.foldbar.core.gesture

/**
 * Decides, event by event, what happens to the home-screen swipe-down touch stream: the panel opens
 * only after the finger has travelled [thresholdPx] down from where the gesture began.
 */
class SwipeGate {
    enum class Phase { START, MOVE, END }
    enum class Decision {
        /** Leave the event to the stock handler. */
        PASS,
        /** Keep the event from the stock handler. */
        SWALLOW,
        /** Open the panel now, and keep the event from the stock handler. */
        OPEN,
    }

    private var active = false
    private var enabled = true
    private var startY = 0f
    private var opened = false

    fun onEvent(phase: Phase, y: Float, thresholdPx: Float, enabledNow: Boolean): Decision {
        if (phase == Phase.START || !active) {
            active = true
            enabled = enabledNow // a gesture is handled one way from start to finish
            startY = y
            opened = false
        }
        if (phase == Phase.END) active = false
        if (!enabled) return Decision.PASS
        if (!opened && y - startY >= thresholdPx) {
            opened = true
            return Decision.OPEN
        }
        return Decision.SWALLOW
    }
}
