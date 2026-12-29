package app.daylight

import android.view.MotionEvent
import kotlin.math.hypot

/** Android forwards pointer streams to the preview only on supported pickers. */
internal class PreviewGesture(val original:Paper, private val aspect:Float) {
    var crop = original.crop
        private set
    private var x = 0f
    private var y = 0f
    private var span = 0f
    private var count = 0

    fun update(event:MotionEvent,w:Int,h:Int) {
        if(w<=0 || h<=0) return
        val n=event.pointerCount
        if(event.actionMasked==MotionEvent.ACTION_POINTER_UP) {
            count=0
            return
        }
        if(n !in 1..2) { count=0;return }
        val cx=(event.x+event.getX(n-1))*.5f
        val cy=(event.y+event.getY(n-1))*.5f
        val distance=hypot(event.x-event.getX(n-1),event.y-event.getY(n-1))
        if(event.actionMasked==MotionEvent.ACTION_MOVE && count==n) {
            val scale=if(n==2 && span>1f) distance/span else 1f
            crop=crop.move(aspect,w.toFloat()/h,crop.zoom*scale,(cx-x)/w,(cy-y)/h,x/w,y/h)
        }
        count=n
        x=cx
        y=cy
        span=distance
    }
}
