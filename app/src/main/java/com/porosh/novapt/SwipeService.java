package com.porosh.novapt;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.view.accessibility.AccessibilityEvent;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.WindowManager;

public final class SwipeService extends AccessibilityService {
  static volatile SwipeService current;
  @Override public void onServiceConnected(){current=this;}
  @Override public void onAccessibilityEvent(AccessibilityEvent e){}
  @Override public void onInterrupt(){}
  @Override public void onDestroy(){if(current==this)current=null;super.onDestroy();}
  boolean swipe(Commands.Kind command){
    int w=getResources().getDisplayMetrics().widthPixels,h=getResources().getDisplayMetrics().heightPixels;
    if(android.os.Build.VERSION.SDK_INT>=30){
      Rect b=getSystemService(WindowManager.class).getCurrentWindowMetrics().getBounds();w=b.width();h=b.height();
    }
    if(w<=0||h<=0)return false;
    float x=w*.5f,y=h*.54f, endX=x,endY=y;
    switch(command){
      case DOWN:y=h*.72f;endY=h*.30f;break;
      case UP:y=h*.30f;endY=h*.72f;break;
      case LEFT:x=w*.73f;endX=w*.27f;break;
      case RIGHT:x=w*.27f;endX=w*.73f;break;
      default:return false;
    }
    Path p=new Path();p.moveTo(x,y);p.lineTo(endX,endY);
    return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,260)).build(),null,null);
  }
}
