package com.porosh.novapt;
import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Locale;

public final class MainActivity extends Activity implements RecognitionListener {
  private static final String PAGE="file:///android_asset/index.html";
  private final Handler handler=new Handler(Looper.getMainLooper());
  private WebView web;
  private KeyVault vault;
  private final java.util.concurrent.ExecutorService executor=java.util.concurrent.Executors.newSingleThreadExecutor();
  private boolean cloudBusy=false;
  private SpeechRecognizer recognizer;
  private TextToSpeech speech;
  private boolean offline=true, speaking=false, ttsReady=false, listening=false, awaitingCommand=false;
  @Override public void onCreate(Bundle b){
    super.onCreate(b);
    getWindow().setStatusBarColor(0xff080c20);getWindow().setNavigationBarColor(0xff080c20);
    offline=getPreferences(0).getBoolean("offline",false);
    vault=new KeyVault(this);
    speaking=getPreferences(0).getBoolean("speaking",false);
    web=new WebView(this);web.setBackgroundColor(0xff080c20);setContentView(web);
    if(Build.VERSION.SDK_INT>=35){web.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets edges=insets.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(edges.left,edges.top,edges.right,edges.bottom);return insets;});}
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setBlockNetworkLoads(true);
    web.getSettings().setAllowFileAccess(false);
    web.getSettings().setAllowContentAccess(false);
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return !PAGE.equals(req.getUrl().toString());}
      @Override public void onPageFinished(WebView v,String url){if(PAGE.equals(url))js("nativeMode("+offline+","+speaking+")");}
    });
    web.addJavascriptInterface(new Bridge(),"NovaNative");
    web.loadUrl(PAGE);
    speech=new TextToSpeech(this,status->{
      if(status==TextToSpeech.SUCCESS && speech!=null)ttsReady=speech.setLanguage(Locale.forLanguageTag("bn-BD"))>=0;
    });
  }
  public final class Bridge {
    @JavascriptInterface public void listen(){runOnUiThread(()->begin(true));}
    @JavascriptInterface public void stop(){runOnUiThread(()->{cancel();ui(false,"বন্ধ আছে");});}
    @JavascriptInterface public void command(String value){if(value!=null&&value.length()<=220)runOnUiThread(()->execute(value,false));}
    @JavascriptInterface public void apiSettings(){runOnUiThread(()->showKeySettings());}
    @JavascriptInterface public void ask(String query){if(query!=null&&query.length()<=600)runOnUiThread(()->askCloud(query));}
    @JavascriptInterface public void accessibility(){runOnUiThread(()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));}
    @JavascriptInterface public void mode(boolean local){runOnUiThread(()->{
      cancel();offline=local;getPreferences(0).edit().putBoolean("offline",offline).apply();js("nativeMode("+offline+","+speaking+")");
      ui(false,offline?"অফলাইন ভয়েস মোড":"সিস্টেম ভয়েস সেবা নির্বাচিত");
    });}
    @JavascriptInterface public void tts(boolean enabled){runOnUiThread(()->{
      speaking=enabled;getPreferences(0).edit().putBoolean("speaking",speaking).apply();
      js("nativeMode("+offline+","+speaking+")");
    });}
  }
  private void showKeySettings(){
    final android.widget.EditText input=new android.widget.EditText(this);
    input.setSingleLine(true);
    input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
    input.setSaveEnabled(false);
    if(Build.VERSION.SDK_INT>=26)input.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
    input.setHint(vault.has()?"কী সেভ আছে · বদলাতে নতুন কী লিখুন":"Gemini API key");
    android.widget.LinearLayout fields=new android.widget.LinearLayout(this);
    fields.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad=(int)(20*getResources().getDisplayMetrics().density);
    fields.setPadding(pad,0,pad,0);
    android.widget.TextView info=new android.widget.TextView(this);
    info.setText("শুধু Google AI Studio-এর Free Tier প্রকল্পের কী ব্যবহার করুন। AI প্রশ্নের টেক্সট Google-এ যাবে; অ্যাপ খোলা বা টর্চের নির্দেশ যাবে না। কী ফোনেই এনক্রিপ্ট হয়ে থাকবে।");
    fields.addView(info);fields.addView(input);
    android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this)
      .setTitle("Gemini 3.1 Flash-Lite")
      .setView(fields).setNegativeButton("বন্ধ",null)
      .setNeutralButton("কী মুছুন",(d,w)->{vault.clear();reply("ফোন থেকে API key সরানো হয়েছে।");})
      .setPositiveButton("সেভ",null).create();
    if(dialog.getWindow()!=null)dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    dialog.setOnShowListener(x->dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
      String key=input.getText().toString().trim();
      if(!key.matches("[A-Za-z0-9_-]{20,180}")){input.setError("সঠিক Gemini API key লিখুন");return;}
      try{vault.save(key);input.setText("");dialog.dismiss();reply("API key এই ফোনে সেভ হয়েছে। Chat থেকে AI-কে প্রশ্ন করুন।");}
      catch(Exception e){input.setError("ফোনে কী সেভ করা গেল না");}
    }));
    dialog.show();
  }
  private void askCloud(String text){
    final String prompt=text.trim();
    if(prompt.isEmpty()||prompt.length()>600){reply("৬০০ অক্ষরের মধ্যে প্রশ্ন লিখুন।");return;}
    if(!vault.has()){reply("আগে Settings থেকে Gemini API key সেভ করুন।");return;}
    if(cloudBusy){reply("আগের প্রশ্নের উত্তর আসছে।");return;}
    cloudBusy=true;js("nativeChat()");
    ui(true,"Gemini উত্তর তৈরি করছে…");
    executor.execute(()->{
      String answer;
      try{
        String key=vault.read();
        answer=key==null?"API key পাওয়া যায়নি।":GeminiClient.ask(key,prompt);
      }catch(Exception e){answer="Gemini-তে সংযোগ বা কী পড়া যায়নি। সেটিংস এবং নেটওয়ার্ক দেখুন।";}
      final String result=answer;
      runOnUiThread(()->{cloudBusy=false;if(!isDestroyed()&&!isFinishing())reply(result);});
    });
  }
  private void js(String code){if(web!=null)web.evaluateJavascript("window."+code,null);}
  private void ui(boolean active,String message){js("nativeState("+active+","+JSONObject.quote(message)+")");}
  private void reply(String message){ui(false,message);js("nativeReply("+JSONObject.quote(message)+")");if(speech!=null&&speaking&&ttsReady)speech.speak(message,TextToSpeech.QUEUE_FLUSH,null,"nova-reply");}
  private void cancel(){listening=false;awaitingCommand=false;if(recognizer!=null){recognizer.cancel();recognizer.destroy();recognizer=null;}}
  private void begin(boolean resetTurn){
    if(resetTurn)awaitingCommand=false;
    if(listening)return;
    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
      requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},10);return;
    }
    try{
      if(recognizer!=null){recognizer.destroy();recognizer=null;}
      if(offline){
        if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){
          reply("এই ফোনে অফলাইন ভয়েস পাওয়া যায়নি। Chat-এ লিখে কমান্ড দিন।");return;
        }
        recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
      } else {
        if(!SpeechRecognizer.isRecognitionAvailable(this)){reply("এই ফোনে সিস্টেম ভয়েস সেবা নেই।");return;}
        recognizer=SpeechRecognizer.createSpeechRecognizer(this);
      }
      recognizer.setRecognitionListener(this);
      Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"bn-BD")
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
      if(offline)i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
      listening=true;ui(true,"মাইক খুলছে…");recognizer.startListening(i);
    }catch(RuntimeException e){cancel();reply("ভয়েস চালু হয়নি। লিখে চেষ্টা করুন।");}
  }
  @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);if(r==10&&grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)begin(true);else if(r==10)reply("মাইকের অনুমতি নেই। লিখে কমান্ড দিন।");}
  @Override public void onReadyForSpeech(Bundle b){ui(true,"শুনছি…");}
  @Override public void onBeginningOfSpeech(){}
  @Override public void onRmsChanged(float r){}
  @Override public void onBufferReceived(byte[] b){}
  @Override public void onEndOfSpeech(){ui(true,"নির্দেশ বুঝছি…");}
  @Override public void onEvent(int t,Bundle b){}
  @Override public void onPartialResults(Bundle b){}
  @Override public void onError(int error){
    if(!listening)return;
    boolean local=offline;cancel();
    if(error==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)reply("মাইকের অনুমতি নেই।");
    else if(local&&(error==SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED||error==SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE))reply("এই ফোনে অফলাইন বাংলা ভাষা মডেল নেই। লিখে নির্দেশ দিন।");
    else reply("কথাটা ধরা যায়নি। আবার Start চাপুন বা Chat-এ লিখুন।");
  }
  @Override public void onResults(Bundle b){
    if(!listening)return;listening=false;
    ArrayList<String> result=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
    if(result==null||result.isEmpty()){reply("কথাটা ধরা যায়নি।");return;}
    String value=result.get(0);js("nativeHeard("+JSONObject.quote(value)+")");execute(value,true);
  }
  private void execute(String input,boolean spoken){
    Commands.Command c=Commands.parse(input);
    try{
      switch(c.kind){
        case WAKE:
          if(spoken&&!awaitingCommand){awaitingCommand=true;ui(true,"Nova প্রস্তুত। নির্দেশ দিন।");handler.postDelayed(()->{if(awaitingCommand)begin(false);},320);}
          else {awaitingCommand=false;reply("Nova প্রস্তুত। Start চেপে নির্দেশ দিন।");}
          return;
        case HOME:
          awaitingCommand=false;
          startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
          reply("হোম স্ক্রিনে গিয়েছি। কোনো অ্যাপ Force stop করা হয়নি।");return;
        case ASK:
          awaitingCommand=false;askCloud(c.arg);return;
        case DIAL:
          awaitingCommand=false;
          startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",c.arg,null)));
          reply("ডায়ালার খোলা হয়েছে। কল দিতে নিজে কল বোতাম চাপুন।");return;
        case TORCH_ON:case TORCH_OFF:
          awaitingCommand=false;setTorch(c.kind==Commands.Kind.TORCH_ON);return;
        case OPEN:case SEARCH:
          awaitingCommand=false;openApp(c.arg,c.kind==Commands.Kind.SEARCH?c.extra:null);return;
        case UP:case DOWN:case LEFT:case RIGHT:
          awaitingCommand=false;
          if(SwipeService.current==null){reply("স্ক্রলের জন্য Permissions থেকে Nova Gestures চালু করুন।");return;}
          if(!moveTaskToBack(true)){reply("আগের অ্যাপ সামনে আনা যায়নি।");return;}
          handler.postDelayed(()->{SwipeService service=SwipeService.current;if(service!=null)service.swipe(c.kind);},500);return;
        default:awaitingCommand=false;reply("এই নির্দেশটা সমর্থিত নয়। Tools-এ কমান্ডের উদাহরণ দেখুন।");
      }
    }catch(RuntimeException e){reply("এই কাজটি ফোনে চালানো যায়নি।");}
  }
  private void setTorch(boolean on){
    try{
      CameraManager mgr=getSystemService(CameraManager.class);
      for(String id:mgr.getCameraIdList()){
        if(Boolean.TRUE.equals(mgr.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))){
          mgr.setTorchMode(id,on);reply(on?"টর্চ চালু।":"টর্চ বন্ধ।");return;
        }
      }
      reply("এই ফোনে টর্চ পাওয়া যায়নি।");
    }catch(Exception e){reply("টর্চ চালানো যায়নি; ক্যামেরা অন্য কাজে ব্যস্ত থাকতে পারে।");}
  }
  private static String clean(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}\\s]+","").replace("য়","য়");}
  private void openApp(String arg,String query){
    String q=clean(arg), target=null;Intent launch=null;
    if(q.matches("whatsapp|হোয়াটসঅ্যাপ|হোয়াটসঅ্যাপ|হোয়াটসআপ|ওয়াটসঅ্যাপ"))target="com.whatsapp";
    else if(q.matches("facebook|ফেসবুক"))target="com.facebook.katana";
    else if(q.matches("messenger|মেসেঞ্জার"))target="com.facebook.orca";
    else if(q.matches("youtube|ইউটিউব"))target="com.google.android.youtube";
    else if(q.matches("chrome|ক্রোম"))target="com.android.chrome";
    else if(q.matches("camera|ক্যামেরা"))target=""; // Standard camera intent when opening.
    if("".equals(target)&&query==null){startActivity(new Intent("android.media.action.IMAGE_CAPTURE"));reply("ক্যামেরা খোলা হয়েছে।");return;}
    PackageManager pm=getPackageManager();
    if(target==null){
      Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
      for(ResolveInfo item:pm.queryIntentActivities(launcher,0)){
        if(item.activityInfo!=null&&item.activityInfo.exported&&clean(item.loadLabel(pm).toString()).equals(q)&&!item.activityInfo.packageName.equals(getPackageName())){
          if(target!=null&&!target.equals(item.activityInfo.packageName)){reply("একই নামে একাধিক অ্যাপ পাওয়া গেছে।");return;}
          target=item.activityInfo.packageName;
        }
      }
    }
    if(target==null||target.isEmpty()){reply("ঠিক এই নামে কোনো সমর্থিত অ্যাপ পাওয়া যায়নি।");return;}
    if(query!=null){
      Intent find=new Intent(Intent.ACTION_SEARCH).setPackage(target).putExtra(android.app.SearchManager.QUERY,query);
      if(find.resolveActivity(pm)==null){reply("এই অ্যাপ বাইরে থেকে সার্চ নিতে দেয় না।");return;}
      startActivity(find);reply("সার্চ নির্দেশ পাঠানো হয়েছে।");return;
    }
    launch=pm.getLaunchIntentForPackage(target);
    if(launch==null){reply("অ্যাপটি ইনস্টল নেই অথবা খোলা যাচ্ছে না।");return;}
    startActivity(launch);reply("অ্যাপ খোলা হয়েছে।");
  }
  @Override protected void onStop(){super.onStop();cancel();}
  @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);executor.shutdownNow();cancel();if(speech!=null){speech.shutdown();speech=null;}if(web!=null){web.removeJavascriptInterface("NovaNative");web.destroy();web=null;}super.onDestroy();}
}
