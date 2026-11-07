package com.parekargulshan.gesturelauncher;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.view.*;
import android.widget.TextView;

public class FloatingButtonService extends Service {
    public static boolean running=false;
    WindowManager wm; View bubble; WindowManager.LayoutParams params;
    @Override public void onCreate(){
        super.onCreate(); wm=(WindowManager)getSystemService(WINDOW_SERVICE);
        TextView v=new TextView(this); v.setText("G"); v.setTextColor(Color.WHITE); v.setTextSize(21); v.setGravity(Gravity.CENTER);
        GradientDrawable bg=new GradientDrawable(); bg.setColor(Color.rgb(37,99,235)); bg.setShape(GradientDrawable.OVAL); bg.setStroke(2,Color.WHITE); v.setBackground(bg);
        params=new WindowManager.LayoutParams(58,58,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.END; params.x=20; params.y=260;
        v.setOnTouchListener(new View.OnTouchListener(){float sx,sy;int ox,oy;
            public boolean onTouch(View view,MotionEvent e){
                if(e.getAction()==MotionEvent.ACTION_DOWN){sx=e.getRawX();sy=e.getRawY();ox=params.x;oy=params.y;return true;}
                if(e.getAction()==MotionEvent.ACTION_MOVE){params.x=ox+(int)(sx-e.getRawX());params.y=oy+(int)(e.getRawY()-sy);wm.updateViewLayout(bubble,params);return true;}
                if(e.getAction()==MotionEvent.ACTION_UP){if(Math.abs(e.getRawX()-sx)<12&&Math.abs(e.getRawY()-sy)<12){Intent i=new Intent(FloatingButtonService.this,MainActivity.class);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);i.putExtra("open_pad",true);startActivity(i);}return true;}return true;
            }});
        bubble=v; wm.addView(bubble,params); running=true;
    }
    @Override public int onStartCommand(Intent i,int f,int id){return START_STICKY;}
    @Override public void onDestroy(){if(wm!=null&&bubble!=null)wm.removeView(bubble);running=false;super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
