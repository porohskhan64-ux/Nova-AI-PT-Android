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
    cueHandler.removeCallbacks(removeCue);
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
    badge.setFocusable(false);badge.setClickable(false);
    badge.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
    android.graphics.drawable.GradientDrawable ring=new android.graphics.drawable.GradientDrawable();
    ring.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    ring.setColor(0xff10182e);ring.setStroke(Math.max(1,Math.round(2*density)),0xff6ee9ff);
    badge.setBackground(ring);badge.setClipToOutline(true);
    badge.setPadding(Math.round(density*2),Math.round(density*2),Math.round(density*2),Math.round(density*2));
    if(cueImage!=null)badge.setImageBitmap(cueImage);else badge.setImageResource(R.drawable.nova_pt);
    WindowManager wm=getSystemService(WindowManager.class);
    WindowManager.LayoutParams params=new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|
      WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,android.graphics.PixelFormat.TRANSLUCENT);
    params.gravity=android.view.Gravity.TOP|android.view.Gravity.RIGHT;
    params.x=inset;params.y=Math.round(106*density);
    badge.setAlpha(0f);badge.setScaleX(.82f);badge.setScaleY(.82f);badge.setTranslationX(inset*.6f);
    try{wm.addView(badge,params);}catch(RuntimeException e){return;}
    cornerCue=badge;
    badge.animate().alpha(1f).scaleX(1f).scaleY(1f).translationX(0f).setDuration(190)
      .withEndAction(()->{
        if(cornerCue!=badge)return;
        badge.animate().alpha(0f).scaleX(.32f).scaleY(.32f).translationX(inset*.4f)
          .setStartDelay(930).setDuration(330).withEndAction(removeCue).start();
      }).start();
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
