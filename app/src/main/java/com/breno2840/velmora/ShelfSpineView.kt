package com.breno2840.velmora

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View

class ShelfSpineView(context: Context, private val bookTitle: String, index: Int) : View(context) {
    private val palette = intArrayOf(
        Color.rgb(91,49,45), Color.rgb(54,70,65), Color.rgb(94,75,52),
        Color.rgb(54,57,77), Color.rgb(106,83,68), Color.rgb(67,69,57),
        Color.rgb(76,48,67), Color.rgb(73,62,51)
    )
    private val base = palette[((bookTitle.hashCode() + index) % palette.size + palette.size) % palette.size]
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w=width.toFloat(); val h=height.toFloat()
        if (w<=0f || h<=0f) return
        paint.color=Color.argb(90,0,0,0)
        canvas.drawRoundRect(3f,5f,w-1f,h-1f,5f,5f,paint)
        paint.shader=LinearGradient(0f,0f,w,0f,
            intArrayOf(Color.rgb(18,17,16),base,lighten(base,24),darken(base,34),darken(base,58)),
            null,Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f,0f,w-4f,h-5f,5f,5f,paint)
        paint.shader=null
        paint.color=Color.argb(95,255,245,220)
        canvas.drawRoundRect(5f,7f,7f,h-13f,1f,1f,paint)
        paint.color=Color.argb(125,218,190,143)
        canvas.drawRect(6f,16f,w-10f,18f,paint)
        canvas.drawRect(6f,h-23f,w-10f,h-21f,paint)
        paint.color=Color.argb(120,15,12,10)
        canvas.drawRect(w-9f,5f,w-5f,h-8f,paint)
        val title=bookTitle.trim().ifBlank{"Sem título"}
        paint.color=Color.rgb(239,224,194)
        paint.textSize=(w*.22f).coerceIn(9f,13f)
        paint.typeface=android.graphics.Typeface.create("serif",android.graphics.Typeface.BOLD)
        paint.textAlign=Paint.Align.CENTER
        canvas.save()
        canvas.rotate(-90f,w/2f,h/2f)
        val maxWidth=h-52f
        var fitted=title
        while(fitted.length>3 && paint.measureText("$fitted…")>maxWidth) fitted=fitted.dropLast(1)
        if(fitted!=title) fitted="$fitted…"
        canvas.drawText(fitted,w/2f,h/2f+paint.textSize*.34f,paint)
        canvas.restore()
        paint.textAlign=Paint.Align.LEFT
        paint.typeface=android.graphics.Typeface.DEFAULT
    }
    private fun lighten(c:Int,a:Int)=Color.rgb((Color.red(c)+a).coerceAtMost(255),(Color.green(c)+a).coerceAtMost(255),(Color.blue(c)+a).coerceAtMost(255))
    private fun darken(c:Int,a:Int)=Color.rgb((Color.red(c)-a).coerceAtLeast(0),(Color.green(c)-a).coerceAtLeast(0),(Color.blue(c)-a).coerceAtLeast(0))
}
