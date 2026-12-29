package app.daylight

import kotlin.math.*

/** Fractional center in source coordinates. Zoom 1 is the smallest edge-to-edge scale. */
data class Crop(val zoom: Float = 1f, val cx: Float = .5f, val cy: Float = .5f) {
    init { require(zoom in 1f..4f && cx in 0f..1f && cy in 0f..1f) }

    fun window(sourceAspect: Float, targetAspect: Float): Window {
        require(sourceAspect > 0f && targetAspect > 0f)
        val width = min(1f, targetAspect / sourceAspect) / zoom
        val height = min(1f, sourceAspect / targetAspect) / zoom
        return Window((cx - width/2).coerceIn(0f,1f-width),
            (cy - height/2).coerceIn(0f,1f-height),width,height)
    }

    /** Fractions use the gesture viewport. Keep the point between the fingers anchored. */
    fun move(sourceAspect: Float, targetAspect: Float, newZoom: Float,
             panX: Float = 0f, panY: Float = 0f, focusX: Float = .5f, focusY: Float = .5f): Crop {
        val old = window(sourceAspect,targetAspect)
        val next = copy(zoom = newZoom.coerceIn(1f,4f))
        val new = next.window(sourceAspect,targetAspect)
        fun center(start: Float, before: Float, after: Float, focus: Float, delta: Float) =
            (start + before*focus - after*(focus + delta - .5f)).coerceIn(after/2,1f-after/2)
        return next.copy(cx = center(old.left,old.width,new.width,focusX,panX),
            cy = center(old.top,old.height,new.height,focusY,panY))
    }

    data class Window(val left: Float, val top: Float, val width: Float, val height: Float) {
        fun pixels(w: Int,h: Int): Region {
            val widthPx = (width*w).roundToInt().coerceIn(1,w)
            val heightPx = (height*h).roundToInt().coerceIn(1,h)
            return Region((left*w).roundToInt().coerceIn(0,w-widthPx),
                (top*h).roundToInt().coerceIn(0,h-heightPx),widthPx,heightPx)
        }
    }
    data class Region(val left: Int, val top: Int, val width: Int, val height: Int)
}
