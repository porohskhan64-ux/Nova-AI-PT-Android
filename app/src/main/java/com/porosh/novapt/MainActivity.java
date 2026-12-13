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
  private boolean pageReady=false,wakeOpenRequested=false;
  private final Runnable startWakeCommand=()->{
    if(!isFinishing()&&!isDestroyed()&&hasWindowFocus())begin(true);
  };
  private Runnable pendingAppLaunch;
  private KeyVault vault;
  private boolean offerCloudFallback=false, handlingCloudProposal=false;
  private android.app.AlertDialog appAsk;
  private AppNameMatcher.Candidate pendingApp;
  private String pendingSearch;
  private boolean waitForAppVoice;
  private final Runnable startAppReply=()->{if(waitForAppVoice&&appAsk!=null&&appAsk.isShowing())begin(false);};
  private final java.util.concurrent.ExecutorService executor=java.util.concurrent.Executors.newSingleThreadExecutor();
  private boolean cloudBusy=false;
  private SpeechRecognizer recognizer;
  private TextToSpeech speech;
  private boolean offline=true, speaking=false, ttsReady=false, listening=false, awaitingCommand=false;
  @Override public void onCreate(Bundle b){
    super.onCreate(b);
    takeWakeIntent(getIntent());
    getWindow().setStatusBarColor(0xff080c20);getWindow().setNavigationBarColor(0xff080c20);
    offline=getPreferences(0).getBoolean("offline",true);
    vault=new KeyVault(this);
    offerCloudFallback=getPreferences(0).getBoolean("cloud_command_fallback",false);
    speaking=getPreferences(0).getBoolean("speaking",false);
    web=new WebView(this);web.setBackgroundColor(0xff080c20);setContentView(web);
    if(Build.VERSION.SDK_INT>=35){web.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets edges=insets.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(edges.left,edges.top,edges.right,edges.bottom);return insets;});}
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setBlockNetworkLoads(true);
    web.getSettings().setAllowFileAccess(false);
    web.getSettings().setAllowContentAccess(false);
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return !PAGE.equals(req.getUrl().toString());}
      @Override public void onPageFinished(WebView v,String url){if(PAGE.equals(url)){pageReady=true;js("nativeMode("+offline+","+speaking+")");maybeOpenWakeCommand();}}
    });
    web.addJavascriptInterface(new Bridge(),"OxeNative");
    web.loadUrl(PAGE);
    speech=new TextToSpeech(this,status->{
      if(status==TextToSpeech.SUCCESS && speech!=null){
        ttsReady=speech.setLanguage(Locale.forLanguageTag("bn-BD"))>=0;
        speech.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener(){
          @Override public void onStart(String id){}
          @Override public void onDone(String id){if("nova-app-question".equals(id))runOnUiThread(startAppReply);}
          @Override public void onError(String id){if("nova-app-question".equals(id))runOnUiThread(()->handler.postDelayed(startAppReply,350));}
        });
      }
    });
  }
  public final class Bridge {
    @JavascriptInterface public void listen(){runOnUiThread(()->begin(true));}
    @JavascriptInterface public void stop(){runOnUiThread(()->{clearAppPrompt();clearPendingLaunch();cancel();ui(false,"বন্ধ আছে");});}
    @JavascriptInterface public void command(String value){if(value!=null&&value.length()<=220)runOnUiThread(()->execute(value,false));}
    @JavascriptInterface public void backgroundWake(){runOnUiThread(()->showBackgroundWake());}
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
  @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);takeWakeIntent(intent);maybeOpenWakeCommand();}
  @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)maybeOpenWakeCommand();}
  private void takeWakeIntent(Intent i){
    if(i!=null&&i.getBooleanExtra(LocalWakeService.EXTRA_RESUME_COMMAND,false)&&LocalWakeService.WAKE_TOKEN.equals(i.getStringExtra(LocalWakeService.EXTRA_WAKE_TOKEN))){
      i.removeExtra(LocalWakeService.EXTRA_RESUME_COMMAND);i.removeExtra(LocalWakeService.EXTRA_WAKE_TOKEN);wakeOpenRequested=true;
    }
  }
  private void maybeOpenWakeCommand(){
    if(!wakeOpenRequested||!pageReady||!hasWindowFocus())return;
    wakeOpenRequested=false;
    stopService(new Intent(this,LocalWakeService.class));
    handler.removeCallbacks(startWakeCommand);
    handler.postDelayed(startWakeCommand,450);
  }
  private void showBackgroundWake(){
    if(!BuildConfig.OXE_WAKE_TRIAL){reply("ব্যাকগ্রাউন্ড ডাক এই বিল্ডে চালু নেই।");return;}
    if(LocalWakeService.running){
      stopService(new Intent(this,LocalWakeService.class));reply("ব্যাকগ্রাউন্ড মাইক বন্ধ করা হয়েছে।");return;
    }
    new android.app.AlertDialog.Builder(this).setTitle("অফলাইনে ব্যাকগ্রাউন্ড ডাক যাচাই")
     .setMessage("আপনি চালু করলে মাইক ব্যাকগ্রাউন্ডে ‘হেই’ এবং O/X/E শুনবে। অডিও রেকর্ড বা আপলোড করা হয় না। নোটিফিকেশনে ‘বন্ধ করুন’ থাকবে। ভুল শোনা সম্ভব; ডাক পেলে কোনো অ্যাপ বা কল নিজে থেকে চালাবে না।")
     .setNegativeButton("না",null).setPositiveButton("চালু করুন",(d,button)->ensureWakePermissions()).show();
  }
  private void ensureWakePermissions(){
    java.util.ArrayList<String> needed=new java.util.ArrayList<>();
    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.RECORD_AUDIO);
    if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)needed.add(Manifest.permission.POST_NOTIFICATIONS);
    if(!needed.isEmpty()){requestPermissions(needed.toArray(new String[0]),24);return;}
    handler.postDelayed(this::startVisibleWakeService,250);
  }
  private void startVisibleWakeService(){
    android.app.NotificationManager nm=getSystemService(android.app.NotificationManager.class);
    if(isFinishing()||!hasWindowFocus())return;
    if(nm==null||!nm.areNotificationsEnabled()||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
      reply("ব্যাকগ্রাউন্ড শ্রবণের জন্য মাইক ও নোটিফিকেশন অনুমতি প্রয়োজন।");return;
    }
    cancel();
    try{startForegroundService(new Intent(this,LocalWakeService.class));reply("ব্যাকগ্রাউন্ড ডাক শোনার চেষ্টা চালু হচ্ছে। নোটিফিকেশন দেখুন।");}
    catch(RuntimeException denied){reply("এই অবস্থায় ফোন ব্যাকগ্রাউন্ড মাইক চালু করতে দেয়নি।");}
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
    android.widget.CheckBox fallback=new android.widget.CheckBox(this);
    fallback.setText("লোকালভাবে না বুঝলে নির্দেশের লেখা স্বয়ংক্রিয়ভাবে Gemini-কে পাঠান");
    fallback.setChecked(offerCloudFallback);
    fallback.setOnCheckedChangeListener((button,checked)->{
      offerCloudFallback=checked;
      getPreferences(0).edit().putBoolean("cloud_command_fallback",checked).apply();
    });
    fields.addView(fallback);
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
    if(LocalWakeService.running){
      stopService(new Intent(this,LocalWakeService.class));handler.postDelayed(startWakeCommand,450);return;
    }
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
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"bn".equals(Locale.getDefault().getLanguage())?Locale.getDefault().toLanguageTag():"bn-BD")
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
      if(offline)i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
      listening=true;ui(true,"মাইক খুলছে…");recognizer.startListening(i);
    }catch(RuntimeException e){cancel();reply("ভয়েস চালু হয়নি। লিখে চেষ্টা করুন।");}
  }
  @Override public void onRequestPermissionsResult(int r,String[] p,int[] grants){super.onRequestPermissionsResult(r,p,grants);if(r==24){handler.postDelayed(()->{if(hasWindowFocus())startVisibleWakeService();else reply("অ্যাপ সামনে এনে আবার চালু করুন।");},350);return;}if(r==10&&grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)begin(true);else if(r==10)reply("মাইকের অনুমতি নেই। লিখে কমান্ড দিন।");}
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
    String value=result.get(0);js("nativeHeard("+JSONObject.quote(value)+")");
    if(pendingApp!=null&&waitForAppVoice){
      int decision=AppNameMatcher.confirmation(value);
      if(decision>0){resolveAppPrompt(true);return;}
      if(decision<0){resolveAppPrompt(false);return;}
      ui(false,"হ্যাঁ বা না বোতামটি বেছে নিন।");return;
    }
    execute(value,true);
  }
  private void execute(String input,boolean spoken){
    Commands.Command c=Commands.parse(input);
    try{
      switch(c.kind){
        case WAKE:
          if(spoken&&!awaitingCommand){awaitingCommand=true;ui(true,"অক্ষি প্রস্তুত। নির্দেশ দিন।");handler.postDelayed(()->{if(awaitingCommand)begin(false);},320);}
          else {awaitingCommand=false;reply("অক্ষি প্রস্তুত। Start চেপে নির্দেশ দিন।");}
          return;
        case HOME:
          awaitingCommand=false;
          startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
          reply("হোম স্ক্রিনে গিয়েছি। কোনো অ্যাপ Force stop করা হয়নি।");return;
        case ASK:
          awaitingCommand=false;askCloud(c.arg);return;
        case NO_ACTION:
          awaitingCommand=false;reply("কোনো কাজ করা হয়নি।");return;
        case DIAL:
          awaitingCommand=false;
          startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",c.arg,null)));
          reply("ডায়ালার খোলা হয়েছে। কল দিতে নিজে কল বোতাম চাপুন।");return;
        case TORCH_ON:case TORCH_OFF:
          awaitingCommand=false;setTorch(c.kind==Commands.Kind.TORCH_ON);return;
        case OPEN:case SEARCH:
          awaitingCommand=false;openApp(c.arg,c.kind==Commands.Kind.SEARCH?c.extra:null,spoken);return;
        case UP:case DOWN:case LEFT:case RIGHT:
          awaitingCommand=false;
          if(SwipeService.current==null){reply("স্ক্রলের জন্য Permissions থেকে OXE Gestures চালু করুন।");return;}
          if(!moveTaskToBack(true)){reply("আগের অ্যাপ সামনে আনা যায়নি।");return;}
          handler.postDelayed(()->{SwipeService service=SwipeService.current;if(service!=null)service.swipe(c.kind);},500);return;
        default:awaitingCommand=false;unknownCommand(input);
      }
    }catch(RuntimeException e){reply("এই কাজটি ফোনে চালানো যায়নি।");}
  }
  private void unknownCommand(String text){
    if(handlingCloudProposal||!offerCloudFallback||!vault.has()){reply("এই নির্দেশটি লোকালভাবে মেলেনি। Tools-এ উদাহরণ দেখুন।");return;}
    String lowered=text.toLowerCase(java.util.Locale.ROOT);
    if(text.length()>220 || lowered.matches("(?s).*[0-9০-৯]{3,}.*")
       || lowered.matches("(?s).*(?:https?://|@|পাসওয়ার্ড|পাসওয়ার্ড|ওটিপি|ও টি পি|password|otp|passcode|api key|এপিআই|পিন|নম্বর|নাম্বার).*")){
      reply("নির্দেশে নম্বর, লিংক বা ব্যক্তিগত তথ্য থাকতে পারে। তাই অনলাইনে পাঠানো হয়নি।");return;
    }
    interpretOnline(text);
  }
  private void interpretOnline(String text){
    if(cloudBusy){reply("আগের অনুরোধটি চলছে।");return;}
    cloudBusy=true;ui(true,"লোকালে বোঝা যায়নি · Gemini দিয়ে বোঝার চেষ্টা…");
    executor.execute(()->{
      String output="";
      try{String key=vault.read();if(key!=null)output=GeminiClient.commandHint(key,text).trim();}
      catch(Exception ignored){}
      final String answer=output;
      runOnUiThread(()->{
        cloudBusy=false;
        if(isDestroyed()||isFinishing())return;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("^OPEN ([\\p{L}\\p{M}\\p{N} ._'-]{2,60})$").matcher(answer);
        final String proposed;
        switch(answer){
          case "HOME":proposed="হোম স্ক্রিনে যাও";break;
          case "TORCH_ON":proposed="টর্চ অন করো";break;
          case "TORCH_OFF":proposed="টর্চ বন্ধ করো";break;
          case "SCROLL_UP":proposed="স্ক্রল আপ করো";break;
          case "SCROLL_DOWN":proposed="স্ক্রল ডাউন করো";break;
          default:proposed=m.matches()?m.group(1).trim()+" খুলে দাও":null;
        }
        if(proposed==null){reply("অনলাইন থেকেও নির্ভরযোগ্য কমান্ড পাওয়া যায়নি। কিছু করা হয়নি।");return;}
        ui(false,"নির্দেশের অর্থ পাওয়া গেছে");
        new android.app.AlertDialog.Builder(this).setTitle("এই কাজটাই করব?")
          .setMessage(proposed).setNegativeButton("না",null)
          .setPositiveButton("করো",(dialog,which)->{
            handlingCloudProposal=true;
            try{execute(proposed,false);}finally{handlingCloudProposal=false;}
          }).show();
      });
    });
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
  private void openApp(String arg,String query,boolean spoken){
    String q=clean(arg), target=null;
    if(q.matches("whatsapp|হোয়াটসঅ্যাপ|হোয়াটসঅ্যাপ|হোয়াটসআপ|ওয়াটসঅ্যাপ"))target="com.whatsapp";
    else if(q.matches("facebook|ফেসবুক"))target="com.facebook.katana";
    else if(q.matches("messenger|মেসেঞ্জার"))target="com.facebook.orca";
    else if(q.matches("youtube|ইউটিউব"))target="com.google.android.youtube";
    else if(q.matches("chrome|ক্রোম"))target="com.android.chrome";
    else if(q.matches("camera|ক্যামেরা"))target=""; // Standard camera intent when opening.
    else if(q.matches("gmail|জিমেইল|জিমেল"))target="com.google.android.gm";
    else if(q.matches("maps|googlemaps|ম্যাপস|গুগলম্যাপস"))target="com.google.android.apps.maps";
    if(q.matches("settings|সেটিংস|সেটিং")&&query==null){openRecognized("@settings","Settings",null,spoken);return;}
    if("".equals(target)&&query==null){openRecognized("@camera","Camera",null,spoken);return;}
    if(target==null){matchInstalled(arg,query,spoken);return;}
    String label=arg;
    try{
      PackageManager manager=getPackageManager();
      CharSequence installed=manager.getApplicationLabel(manager.getApplicationInfo(target,0));
      if(installed!=null&&installed.length()>0)label=installed.toString();
    }catch(PackageManager.NameNotFoundException ignored){}
    openRecognized(target,label,query,spoken);
  }
  private void openRecognized(String target,String label,String query,boolean spoken){
    if(AppNameMatcher.requiresConfirmation(spoken,false,1.0f)){
      confirmApp(new AppNameMatcher.Candidate(target,label),query,spoken);
    }else launchPackage(target,label,query);
  }
  private void matchInstalled(String spokenName,String query,boolean spoken){
    Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    PackageManager pm=getPackageManager();
    java.util.LinkedHashMap<String,AppNameMatcher.Candidate> apps=new java.util.LinkedHashMap<>();
    for(ResolveInfo ri:pm.queryIntentActivities(launcher,0)){
      if(ri.activityInfo==null||!ri.activityInfo.exported||ri.activityInfo.packageName.equals(getPackageName()))continue;
      String pkg=ri.activityInfo.packageName;
      CharSequence name=ri.loadLabel(pm);
      if(name!=null)apps.putIfAbsent(pkg,new AppNameMatcher.Candidate(pkg,name.toString()));
    }
    java.util.List<AppNameMatcher.Match> hits=AppNameMatcher.rank(spokenName,apps.values());
    boolean crossScript=false;
    if(hits.isEmpty()&&Build.VERSION.SDK_INT>=29&&spokenName.matches("(?s).*[\\u0980-\\u09FF].*")){
      try{
        android.icu.text.Transliterator t=android.icu.text.Transliterator.getInstance("Bengali-Latin; NFD; [:Nonspacing Mark:] Remove; NFC");
        hits=AppNameMatcher.rank(t.transliterate(spokenName),apps.values());crossScript=true;
      }catch(IllegalArgumentException ignored){}
    }
    if(hits.isEmpty()){
      if(query==null&&!handlingCloudProposal&&offerCloudFallback&&vault.has())unknownCommand(spokenName+" খুলে দাও");
      else reply("এই নামে ইনস্টল করা কোনো অ্যাপ মেলেনি। অ্যাপের আইকনের নিচের নামটা বলুন।");
      return;
    }
    if(AppNameMatcher.canAutoOpen(hits)&&!AppNameMatcher.requiresConfirmation(spoken,crossScript,hits.get(0).score)){
      AppNameMatcher.Candidate hit=hits.get(0).value;
      launchPackage(hit.id,hit.label,query);return;
    }
    if(hits.size()==1||AppNameMatcher.canAutoOpen(hits)){
      confirmApp(hits.get(0).value,query,spoken);return;
    }
    final java.util.List<AppNameMatcher.Match> options=hits;
    int count=Math.min(options.size(),4);
    String[] choices=new String[count];
    for(int i=0;i<count;i++){
      AppNameMatcher.Candidate app=hits.get(i).value;
      boolean duplicate=false;
      for(int k=0;k<count;k++)if(k!=i&&hits.get(k).value.label.equals(app.label))duplicate=true;
      choices[i]=duplicate?app.label+" ("+app.id+")":app.label;
    }
    new android.app.AlertDialog.Builder(this).setTitle("কোন অ্যাপটি বোঝাতে চেয়েছেন?")
      .setItems(choices,(dialog,pos)->{confirmApp(options.get(pos).value,query,spoken);})
      .setNegativeButton("কোনোটিই নয়",null).show();
  }
  private void confirmApp(AppNameMatcher.Candidate app,String query,boolean spoken){
    clearAppPrompt();
    pendingApp=app;pendingSearch=query;waitForAppVoice=spoken;
    String question="তুমি কি "+app.label+"-এর কথা বলেছ?";
    appAsk=new android.app.AlertDialog.Builder(this).setTitle(question)
      .setMessage(spoken?"হ্যাঁ বা না বলো, অথবা নিচের বোতাম চাপো।":"ঠিক হলে হ্যাঁ চাপো।")
      .setPositiveButton("হ্যাঁ",(d,n)->resolveAppPrompt(true))
      .setNegativeButton("না",(d,n)->resolveAppPrompt(false))
      .setOnCancelListener(d->resolveAppPrompt(false)).create();
    appAsk.show();
    ui(false,question);
    if(spoken){
      if(!ttsReady||speech==null||speech.speak(question,TextToSpeech.QUEUE_FLUSH,null,"nova-app-question")!=TextToSpeech.SUCCESS)
        handler.postDelayed(startAppReply,450);
    }
  }
  private void resolveAppPrompt(boolean yes){
    AppNameMatcher.Candidate choice=pendingApp;
    String query=pendingSearch;
    clearAppPrompt();cancel();
    if(yes&&choice!=null)launchPackage(choice.id,choice.label,query);
    else ui(false,"অ্যাপ খোলা হয়নি।");
  }
  private void clearAppPrompt(){
    handler.removeCallbacks(startAppReply);waitForAppVoice=false;pendingApp=null;pendingSearch=null;
    if(appAsk!=null){appAsk.dismiss();appAsk=null;}
  }
  private void launchPackage(String target,String label,String query){
    PackageManager pm=getPackageManager();
    Intent launch;
    if(target==null||target.isEmpty()){reply("ঠিক এই নামে কোনো সমর্থিত অ্যাপ পাওয়া যায়নি।");return;}
    if("@settings".equals(target)||"@camera".equals(target)){
      try{
        startActivity(new Intent("@settings".equals(target)?Settings.ACTION_SETTINGS:"android.media.action.IMAGE_CAPTURE"));
        reply(label+" খোলা হয়েছে।");
      }catch(android.content.ActivityNotFoundException e){reply("এই ফোনে অ্যাপটি খোলা যায়নি।");}
      return;
    }
    if(query!=null){
      Intent find=new Intent(Intent.ACTION_SEARCH).setPackage(target).putExtra(android.app.SearchManager.QUERY,query);
      if(find.resolveActivity(pm)==null){reply("এই অ্যাপ বাইরে থেকে সার্চ নিতে দেয় না।");return;}
      startActivity(find);reply("সার্চ নির্দেশ পাঠানো হয়েছে।");return;
    }
    launch=pm.getLaunchIntentForPackage(target);
    if(launch==null){reply("অ্যাপটি ইনস্টল নেই অথবা খোলা যাচ্ছে না।");return;}
    if(!android.animation.ValueAnimator.areAnimatorsEnabled()){
      startActivity(launch);reply(label+" খোলা হয়েছে।");return;
    }
    clearPendingLaunch();
    js("nativeLaunchCue()");
    final Intent destination=launch;
    pendingAppLaunch=()->{
      pendingAppLaunch=null;
      if(isFinishing()||isDestroyed()||!hasWindowFocus())return;
      try{
        startActivity(destination);
        reply(label+" খোলা হয়েছে।");
        handler.postDelayed(()->{
          SwipeService service=SwipeService.current;
          if(service!=null)service.showAppSwitchCue();
        },130);
      }catch(RuntimeException e){reply("অ্যাপটি খোলা যায়নি।");}
    };
    handler.postDelayed(pendingAppLaunch,230);
  }
  private void clearPendingLaunch(){
    if(pendingAppLaunch!=null){handler.removeCallbacks(pendingAppLaunch);pendingAppLaunch=null;}
  }
  @Override protected void onStop(){super.onStop();clearPendingLaunch();clearAppPrompt();cancel();}
  @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);executor.shutdownNow();cancel();if(speech!=null){speech.shutdown();speech=null;}if(web!=null){web.removeJavascriptInterface("OxeNative");web.destroy();web=null;}super.onDestroy();}
}
