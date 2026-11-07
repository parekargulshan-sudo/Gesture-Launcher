package com.parekargulshan.gesturelauncher;

import android.content.Context;
import android.graphics.*;
import android.view.*;

public class GesturePad extends View {
    Paint paint=new Paint(3); Path path=new Path(); float minX,minY,maxX,maxY; boolean drawn=false; int points=0;
    public GesturePad(Context c){ super(c); setBackgroundColor(Color.rgb(249,250,251)); paint.setColor(Color.rgb(17,24,39)); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(17); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); }
    @Override protected void onDraw(Canvas c){ super.onDraw(c); c.drawPath(path,paint); }
    @Override public boolean onTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY();
        if(e.getAction()==MotionEvent.ACTION_DOWN){path.reset();minX=maxX=x;minY=maxY=y;points=1;drawn=true;path.moveTo(x,y);invalidate();return true;}
        if(e.getAction()==MotionEvent.ACTION_MOVE){path.lineTo(x,y);minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);points++;invalidate();return true;}
        if(e.getAction()==MotionEvent.ACTION_UP){path.lineTo(x,y);points++;invalidate();return true;} return true;
    }
    void clear(){path.reset();drawn=false;points=0;invalidate();}
    char guess(){
        if(!drawn||points<8)return '?';
        float w=maxX-minX,h=maxY-minY;
        if(w<24||h<24)return '?';
        // Initial heuristic recognizer; intended for experimentation, not handwriting-grade recognition.
        float ratio=w/h;
        if(ratio>1.45f)return 'C';
        if(ratio<0.42f)return 'I';
        return 'S';
    }
}
