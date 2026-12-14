package vn.cuong.doiloa;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Geometric line icons shared by the launcher screen and the small system confirmation. */
final class Glyph extends Drawable {
    static final int SOUND=4, MUTE=5, NEXT=6, EDIT=7, MIC=9;
    static final int MINT=0xff78f2d1, PURPLE=0xffbaacff;
    private final int kind, color;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

    Glyph(int kind,int color,int size) {
        this.kind=kind;
        this.color=color;
        setBounds(0,0,size,size);
    }
    @Override public int getIntrinsicWidth() {return getBounds().width();}
    @Override public int getIntrinsicHeight(){return getBounds().height();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public void setAlpha(int a){pen.setAlpha(a);}
    @Override public void setColorFilter(ColorFilter f){pen.setColorFilter(f);}
    private void path(Canvas canvas,float... points) {
        Path p=new Path();
        p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2) p.lineTo(points[i],points[i+1]);
        canvas.drawPath(p,pen);
    }
    @Override public void draw(Canvas c) {
        int before=c.save();
        Rect r=getBounds();
        c.translate(r.left,r.top);
        c.scale(r.width()/24f,r.height()/24f);
        pen.setStrokeJoin(Paint.Join.ROUND);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setColor(color);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.8f);
        switch(kind) {
            case Protocol.TV:
                c.drawRoundRect(2,4,22,17,2.3f,2.3f,pen);
                path(c,12,17,12,20);
                path(c,7,20,17,20);
                break;
            case Protocol.OPTICAL:
                c.drawRoundRect(5,2,19,22,2.6f,2.6f,pen);
                c.drawCircle(12,14.4f,3.9f,pen);
                pen.setStyle(Paint.Style.FILL);
                c.drawCircle(12,6.5f,1.35f,pen);
                break;
            case Protocol.TOGGLE:
                path(c,3,7,20.5f,7,16.5f,3);
                path(c,21,17,3.5f,17,7.5f,21);
                break;
            case SOUND:
            case MUTE:
                path(c,2,9,6,9,11,5,11,19,6,15,2,15,2,9);
                if(kind==SOUND) {
                    c.drawArc(5,5.5f,17.5f,18.5f,-43,86,false,pen);
                    c.drawArc(1,1.5f,21.5f,22.5f,-43,86,false,pen);
                } else {
                    path(c,16,9.5f,21,14.5f);path(c,16,14.5f,21,9.5f);
                }
                break;
            case NEXT: path(c,9,6,15,12,9,18); break;
            case EDIT:
                path(c,4,16,16.2f,3.8f,20.2f,7.8f,8,20,3,21,4,16);
                path(c,13,7,17,11);
                break;
            case MIC:
                c.drawRoundRect(8.4f,2,15.6f,14,3.6f,3.6f,pen);
                c.drawArc(5,3.5f,19,17.5f,0,180,false,pen);
                path(c,12,17.5f,12,21.5f);
                path(c,8.5f,21.5f,15.5f,21.5f);
                break;
        }
        c.restoreToCount(before);
    }
}
