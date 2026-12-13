package com.porosh.novapt;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.view.accessibility.AccessibilityEvent;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.WindowManager;

public final class SwipeService extends AccessibilityService {
  static volatile SwipeService current;
  private final android.os.Handler cueHandler=new android.os.Handler(android.os.Looper.getMainLooper());
  private android.view.View cornerCue;
  private android.graphics.Bitmap cueImage;
  private final Runnable removeCue=()->clearCue();
  private void clearCue(){
    cueHandler.removeCallbacksAndMessages(null);
    android.view.View old=cornerCue;cornerCue=null;
    if(old!=null){
      old.animate().cancel();
      try{getSystemService(WindowManager.class).removeViewImmediate(old);}catch(RuntimeException ignored){}
    }
  }
  void showAppSwitchCue(){
    if(current!=this||!android.animation.ValueAnimator.areAnimatorsEnabled())return;
    android.app.KeyguardManager lock=getSystemService(android.app.KeyguardManager.class);
    if(lock!=null&&lock.isKeyguardLocked())return;
    clearCue();
    final float density=getResources().getDisplayMetrics().density;
    final int size=Math.round(44*density),inset=Math.round(12*density);
    if(cueImage==null){
      try(java.io.InputStream stream=getAssets().open("asset-1.webp")){
        cueImage=android.graphics.BitmapFactory.decodeStream(stream);
      }catch(java.io.IOException ignored){}
    }
    android.widget.ImageView badge=new android.widget.ImageView(this);
    badge.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    badge.setFocusable(false);badge.setClickable(true);
    badge.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
    android.graphics.drawable.GradientDrawable ring=new android.graphics.drawable.GradientDrawable();
    ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    ring.setColor(0xff10182e);ring.setStroke(Math.max(1,Math.round(2*density)),0xff6ee9ff);
    badge.setBackground(ring);badge.setClipToOutline(true);
    badge.setPadding(Math.round(density*2),Math.round(density*2),Math.round(density*2),Math.round(density*2));
    if(cueImage!=null)badge.setImageBitmap(cueImage);else badge.setImageResource(R.drawable.nova_pt);
    WindowManager wm=getSystemService(WindowManager.class);
    WindowManager.LayoutParams params=new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,android.graphics.PixelFormat.TRANSLUCENT);
    params.gravity=android.view.Gravity.TOP|android.view.Gravity.LEFT;
    int dw=getResources().getDisplayMetrics().widthPixels,dh=getResources().getDisplayMetrics().heightPixels;
    if(android.os.Build.VERSION.SDK_INT>=30){
      Rect bounds=wm.getCurrentWindowMetrics().getBounds();dw=bounds.width();dh=bounds.height();
    }
    final int minX=inset,maxX=Math.max(minX,dw-size-inset);
    final int minY=Math.round(56*density),maxY=Math.max(minY,dh-size-Math.round(60*density));
    android.content.SharedPreferences pos=getSharedPreferences("oxee_bubble",MODE_PRIVATE);
    params.x=minX+Math.round((maxX-minX)*pos.getFloat("x",1f));
    params.y=minY+Math.round((maxY-minY)*pos.getFloat("y",.10f));
    badge.setAlpha(0f);badge.setScaleX(.82f);badge.setScaleY(.82f);
    try{wm.addView(badge,params);}catch(RuntimeException e){return;}
    cornerCue=badge;
    final Runnable fade=()->{
      if(cornerCue!=badge)return;
      badge.animate().alpha(0f).scaleX(.08f).scaleY(.08f).setStartDelay(0)
        .setDuration(300).withEndAction(removeCue).start();
    };
    final float[] touch=new float[2];
    final int[] origin=new int[2];
    badge.setOnTouchListener((view,event)->{
      if(cornerCue!=badge)return false;
      switch(event.getActionMasked()){
        case android.view.MotionEvent.ACTION_DOWN:
          cueHandler.removeCallbacksAndMessages(null);badge.animate().cancel();
          badge.setAlpha(1f);badge.setScaleX(1f);badge.setScaleY(1f);
          touch[0]=event.getRawX();touch[1]=event.getRawY();origin[0]=params.x;origin[1]=params.y;
          cueHandler.postDelayed(removeCue,10000);return true;
        case android.view.MotionEvent.ACTION_MOVE:
          params.x=Math.max(minX,Math.min(maxX,origin[0]+Math.round(event.getRawX()-touch[0])));
          params.y=Math.max(minY,Math.min(maxY,origin[1]+Math.round(event.getRawY()-touch[1])));
          try{wm.updateViewLayout(badge,params);}catch(RuntimeException e){clearCue();}
          return true;
        case android.view.MotionEvent.ACTION_UP:
        case android.view.MotionEvent.ACTION_CANCEL:
          cueHandler.removeCallbacksAndMessages(null);
          pos.edit().putFloat("x",(float)(params.x-minX)/Math.max(1,maxX-minX))
                    .putFloat("y",(float)(params.y-minY)/Math.max(1,maxY-minY)).apply();
          cueHandler.postDelayed(fade,1050);cueHandler.postDelayed(removeCue,1600);return true;
        default:return true;
      }
    });
    badge.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start();
    cueHandler.postDelayed(fade,1250);
    cueHandler.postDelayed(removeCue,1750);
  }
  @Override public void onServiceConnected(){current=this;}
  @Override public void onAccessibilityEvent(AccessibilityEvent e){}
  @Override public void onInterrupt(){clearCue();}
  @Override public void onDestroy(){clearCue();if(current==this)current=null;super.onDestroy();}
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
