package pocket.pad;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Line icons, drawn in a 24 by 24 coordinate system. */
final class Symbol extends Drawable {
    static final int PAD=1, BT=2, HELP=3, RIGHT_ARROW=4, LEFT=5, RIGHT=6, KEYBOARD=7,
            HOME=8, SEARCH=9, APPS=10, VIBRATE=11, SCROLL=12, SPEED=13;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int icon, size;
    Symbol(Context context, int icon, int dp, int color) {
        size = Math.round(dp * context.getResources().getDisplayMetrics().density);
        this.icon = icon;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.7f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }
    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int a) { p.setAlpha(a); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    private void path(Canvas c, float... v) {
        Path path = new Path();
        path.moveTo(v[0], v[1]);
        for (int i=2; i<v.length; i+=2) path.lineTo(v[i],v[i+1]);
        c.drawPath(path,p);
    }
    @Override public void draw(Canvas c) {
        c.save();
        Rect r = getBounds();
        c.translate(r.left,r.top);
        c.scale(r.width()/24f,r.height()/24f);
        switch (icon) {
            case PAD:
                c.drawRoundRect(2,3,22,21,4,4,p);
                path(c,2,16,22,16); path(c,12,16,12,21);
                path(c,9,10,12,7,15,10); path(c,12,7,12,13);
                break;
            case BT:
                path(c,5,6,18,17,11,22,11,2,18,7,5,18); break;
            case HELP:
                c.drawCircle(12,12,9.5f,p);
                c.drawArc(9,6.5f,15,12,195,250,false,p); path(c,12,12,12,13);
                c.drawPoint(12,17,p); break;
            case RIGHT_ARROW:
                path(c,4,12,20,12); path(c,14,6,20,12,14,18); break;
            case LEFT: case RIGHT:
                c.drawRoundRect(5,2,19,22,7,7,p);
                path(c,5,11,19,11); path(c,12,2,12,11);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(icon==LEFT ? 9 : 15,7.5f,1.8f,p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case KEYBOARD:
                c.drawRoundRect(1.5f,5,22.5f,19,3,3,p);
                for(int y=9;y<=12;y+=3) for(int x=6;x<=18;x+=4) c.drawPoint(x,y,p);
                path(c,8,15.5f,16,15.5f); break;
            case HOME:
                path(c,3,10,12,3,21,10,21,20,15,20,15,14,9,14,9,20,3,20,3,10); break;
            case SEARCH:
                c.drawCircle(10,10,7,p); path(c,15,15,21,21); break;
            case APPS:
                c.drawRoundRect(3,5,16,19,3,3,p); path(c,20,6,20,18); break;
            case VIBRATE:
                c.drawRoundRect(7,4,17,20,2,2,p);
                path(c,4,8,4,16); path(c,20,8,20,16); path(c,1,11,1,13); path(c,23,11,23,13); break;
            case SCROLL:
                path(c,4,8,8,4,12,8); path(c,8,4,8,19);
                path(c,12,16,16,20,20,16); path(c,16,20,16,5); break;
            case SPEED:
                c.drawArc(2,4,22,24,155,230,false,p);
                path(c,12,14,17,9); c.drawCircle(12,14,1,p); break;
        }
        c.restore();
    }
}
