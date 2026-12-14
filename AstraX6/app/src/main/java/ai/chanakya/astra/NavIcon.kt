package ai.chanakya.astra

import android.graphics.*
import android.graphics.drawable.Drawable

class NavIcon(val kind:Int, color:Int, val width:Int):Drawable(){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        style=Paint.Style.STROKE;strokeWidth=1.8f;strokeJoin=Paint.Join.ROUND
        strokeCap=Paint.Cap.ROUND;this.color=color
    }
    override fun getIntrinsicHeight()=width
    override fun getIntrinsicWidth()=width
    override fun getOpacity()=PixelFormat.TRANSLUCENT
    override fun setAlpha(alpha:Int){pen.alpha=alpha}
    override fun setColorFilter(filter:ColorFilter?){pen.colorFilter=filter}
    override fun draw(canvas:Canvas){
        canvas.save()
        canvas.translate(bounds.left.toFloat(),bounds.top.toFloat())
        canvas.scale(bounds.width()/24f,bounds.height()/24f)
        when(kind){
            0->canvas.drawPath(Path().apply{moveTo(3f,10f);lineTo(12f,3f);lineTo(21f,10f);lineTo(21f,21f);lineTo(15f,21f);lineTo(15f,14f);lineTo(9f,14f);lineTo(9f,21f);lineTo(3f,21f);close()},pen)
            1->{canvas.drawCircle(12f,12f,9f,pen);canvas.drawCircle(12f,12f,5f,pen);canvas.drawLine(12f,12f,21f,3f,pen)}
            2->{canvas.drawRoundRect(3f,3f,21f,21f,5f,5f,pen);canvas.drawLine(7f,12f,17f,12f,pen);canvas.drawLine(12f,7f,12f,17f,pen)}
            3->{canvas.drawRoundRect(4f,3f,20f,21f,3f,3f,pen);canvas.drawLine(8f,3f,8f,21f,pen);canvas.drawLine(12f,8f,16f,8f,pen)}
            4->{canvas.drawCircle(12f,8f,4f,pen);canvas.drawArc(4f,14f,20f,26f,180f,180f,false,pen)}
        }
        canvas.restore()
    }
}
