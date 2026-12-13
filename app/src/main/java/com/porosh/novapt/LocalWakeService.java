package com.porosh.novapt;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;

public final class LocalWakeService extends Service {
 static final String ACTION_STOP="com.porosh.novapt.STOP_WAKE";
 static final String EXTRA_RESUME_COMMAND="oxe_resume_command";
 static final String EXTRA_WAKE_TOKEN="oxe_wake_token";
 static final String WAKE_TOKEN=java.util.UUID.randomUUID().toString();
 private static final String ACTIVE="oxe-wake-active", HIT="oxe-wake-detected";
 private static final int ACTIVE_ID=4301,HIT_ID=4302,RATE=16000;
 static volatile boolean running=false;
 private volatile boolean active=false;
 private volatile AudioRecord current;
 private Thread worker;
 private android.speech.SpeechRecognizer commandRecognizer;
 private Runnable commandTimeout;
 private android.os.ParcelFileDescriptor commandInput;
 private final Handler main=new Handler(Looper.getMainLooper());
 private volatile long lastHit=0;

 @Override public IBinder onBind(Intent intent){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i==null||ACTION_STOP.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  NotificationManager nm=getSystemService(NotificationManager.class);
  if(!BuildConfig.OXE_WAKE_TRIAL||nm==null||!nm.areNotificationsEnabled()
      ||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){stopSelf();return START_NOT_STICKY;}
  if(active)return START_NOT_STICKY;
  channels(nm);
  if(nm.getNotificationChannel(ACTIVE).getImportance()==NotificationManager.IMPORTANCE_NONE){stopSelf();return START_NOT_STICKY;}
  try{
   Notification notice=activeNotice();
   if(Build.VERSION.SDK_INT>=29)startForeground(ACTIVE_ID,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
   else startForeground(ACTIVE_ID,notice);
  }catch(RuntimeException denied){stopSelf();return START_NOT_STICKY;}
  active=true;running=true;
  startWorker();
  return START_NOT_STICKY;
 }
 private void startWorker(){
  if(!active)return;
  worker=new Thread(this::monitor,"oxe-offline-wake");worker.start();
 }
 private void channels(NotificationManager nm){
  NotificationChannel a=new NotificationChannel(ACTIVE,"OXE · ব্যাকগ্রাউন্ড শ্রবণ",NotificationManager.IMPORTANCE_LOW);
  a.setShowBadge(false);nm.createNotificationChannel(a);
  NotificationChannel b=new NotificationChannel(HIT,"OXE · ডাক শনাক্ত",NotificationManager.IMPORTANCE_DEFAULT);
  b.setShowBadge(false);nm.createNotificationChannel(b);
 }
 private PendingIntent open(boolean command){
  Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  i.putExtra(EXTRA_RESUME_COMMAND,command);if(command)i.putExtra(EXTRA_WAKE_TOKEN,WAKE_TOKEN);
  return PendingIntent.getActivity(this,command?2:1,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private Notification activeNotice(){
  Intent i=new Intent(this,LocalWakeService.class).setAction(ACTION_STOP);
  PendingIntent stop=PendingIntent.getService(this,3,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,ACTIVE).setSmallIcon(android.R.drawable.ic_btn_speak_now)
    .setContentTitle("OXE · অফলাইন ডাক শুনছে").setContentText("মাইক সক্রিয়। অডিও সেভ বা আপলোড হয় না।")
    .setContentIntent(open(false)).addAction(new Notification.Action.Builder(null,"বন্ধ করুন",stop).build())
    .setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
 }
 private void detected(String state){
  main.post(()->{
   if(!active)return;
   long now=SystemClock.elapsedRealtime();lastHit=now;
   NotificationManager nm=getSystemService(NotificationManager.class);if(nm==null||!nm.areNotificationsEnabled())return;
   Notification n=new Notification.Builder(this,HIT).setSmallIcon(android.R.drawable.ic_btn_speak_now)
    .setContentTitle("OXE · "+state).setContentText("অ্যাপ খুলতে চাইলে এখানে চাপুন।")
    .setContentIntent(open(true)).setAutoCancel(true).setTimeoutAfter(9000)
    .setVisibility(Notification.VISIBILITY_PRIVATE).build();
   nm.notify(HIT_ID,n);
  });
 }
 private static String grammar(){
  String[] l={"oh","ex","e"};
  ArrayList<String> tokens=new ArrayList<>();
  for(int a=0;a<3;a++){tokens.add("hey "+l[a]);for(int b=0;b<3;b++)if(b!=a){
   tokens.add("hey "+l[a]+" "+l[b]);for(int c=0;c<3;c++)if(c!=a&&c!=b)tokens.add("hey "+l[a]+" "+l[b]+" "+l[c]);
  }}
  for(String phrase:new String[]{"hey oxy","hey oxe","hey akshi","hey","hey no","hey know","hey e e","hey oxygen","hey alex","[unk]"})tokens.add(phrase);
  for(String phrase:new ArrayList<>(tokens)){if(!phrase.equals("[unk]"))tokens.add(phrase+" [unk]");}
  return new JSONArray(tokens).toString();
 }
 private static double wakeStart(String result,boolean tail){
  try{
   JSONObject json=new JSONObject(result);
   String wordsText=json.optString("text");
   int unknown=wordsText.indexOf(" [unk]");
   if(tail!=(unknown>=0))return -1;
   if(WakeGate.fromRecognizer(tail?wordsText.substring(0,unknown):wordsText).isEmpty())return -1;
   JSONArray words=json.optJSONArray("result");
   int count=(tail?wordsText.substring(0,unknown):wordsText).trim().split(" +").length;
   if(words==null||words.length()<count)return -1;
   for(int i=0;i<count;i++){if(words.getJSONObject(i).optDouble("conf",0)<.86)return -1;}
   return words.getJSONObject(0).optDouble("start",-1);
  }catch(Exception invalid){return -1;}
 }
 private void monitor(){
  AudioRecord recorder=null;
  boolean heard=false;
  short[] ring=Build.VERSION.SDK_INT>=33?new short[RATE*8]:null;
  short[] audio=null;
  long incoming=0;
  try{
   File assets=new File(getFilesDir(),"oxe-vosk-en-015");
   File ready=new File(assets,".ready");
   if(!ready.isFile()){
    copyDir("wake_model",assets,0);
    if(!active)return;
    if(!ready.createNewFile()&&!ready.isFile())throw new java.io.IOException("model marker");
   }
   if(!active)return;
   try(Model model=new Model(assets.getAbsolutePath());Recognizer recognizer=new Recognizer(model,RATE,grammar())){
    recognizer.setWords(true);
    int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
    if(min<=0)throw new java.io.IOException("mic unsupported");
    recorder=new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
     .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE)
     .setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()).setBufferSizeInBytes(Math.max(min,6400)).build();
    if(recorder.getState()!=AudioRecord.STATE_INITIALIZED||!active)return;
    current=recorder;recorder.startRecording();
    short[] buffer=new short[960];
    while(active){
     int len=recorder.read(buffer,0,buffer.length);
     if(len<0)break;
     if(len<=0)continue;
     if(ring!=null)for(int n=0;n<len;n++)ring[(int)((incoming+n)%ring.length)]=buffer[n];
     incoming+=len;
     if(recognizer.acceptWaveForm(buffer,len)&&active&&(SystemClock.elapsedRealtime()-lastHit>4200||lastHit==0)){
      String result=recognizer.getResult();
      double offset=ring==null?-1:wakeStart(result,true);
      if(offset>=0){
       long first=Math.max(0,(long)(offset*RATE)-RATE/6);
       if(first>=incoming-ring.length&&first<incoming){
        audio=new short[(int)(incoming-first)];
        for(int n=0;n<audio.length;n++)audio[n]=ring[(int)((first+n)%ring.length)];
        heard=true;break;
       }
      }
      if(wakeStart(result,false)>=0){heard=true;break;}
     }
    }
    java.util.Arrays.fill(buffer,(short)0);
   }
  }catch(Exception | LinkageError failed){
   // No transcript, identifiers, or audio get logged or retained.
   if(active)main.post(()->{if(active)stopSelf();});
  }finally{
   current=null;
   if(recorder!=null){
    try{recorder.stop();}catch(RuntimeException ignored){}
    recorder.release();
   }
   if(ring!=null)java.util.Arrays.fill(ring,(short)0);
   final boolean recognized=heard;
   final short[] replay=audio;
   main.post(()->{if(!active){if(replay!=null)java.util.Arrays.fill(replay,(short)0);return;}
    if(recognized)startBackgroundCommand(replay);else stopSelf();});
  }
 }
 private void startBackgroundCommand(short[] replay){
  if(!active){if(replay!=null)java.util.Arrays.fill(replay,(short)0);return;}
  if(Build.VERSION.SDK_INT<31||!android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){
    if(replay!=null)java.util.Arrays.fill(replay,(short)0);
    detected("ডাক শুনেছে · অফলাইন বাংলা ভয়েস নেই");
    main.postDelayed(this::startWorker,800);
    return;
  }
  try{
    detected("শুনছি");
    commandRecognizer=android.speech.SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
    commandRecognizer.setRecognitionListener(new android.speech.RecognitionListener(){
      @Override public void onReadyForSpeech(Bundle b){}
      @Override public void onBeginningOfSpeech(){}
      @Override public void onRmsChanged(float r){}
      @Override public void onBufferReceived(byte[] b){}
      @Override public void onEndOfSpeech(){}
      @Override public void onPartialResults(Bundle b){}
      @Override public void onEvent(int type,Bundle b){}
      @Override public void onError(int error){finishBackgroundCommand("ফোনে ভয়েস নির্দেশ পাওয়া যায়নি");}
      @Override public void onResults(Bundle b){
        ArrayList<String> heard=b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
        String words=heard==null||heard.isEmpty()?"":heard.get(0);
        if(replay!=null){
         java.util.regex.Matcher m=REPLAY_PREFIX.matcher(words.trim());
         words=m.find()?words.trim().substring(m.end()).trim():"";
        }
        String outcome=words.isEmpty()?"পুরো নির্দেশ ধরা যায়নি":runOnlySafeCommand(words);
        finishBackgroundCommand(outcome);
      }
    });
    Intent i=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"bn-BD");
    i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    i.putExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
    i.putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS,1);
    commandTimeout=()->finishBackgroundCommand("নির্দেশ শোনার সময় শেষ");
    main.postDelayed(commandTimeout,10000);
    if(replay!=null){
     android.os.ParcelFileDescriptor[] pipe=android.os.ParcelFileDescriptor.createPipe();
     commandInput=pipe[0];
     i.putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE,commandInput);
     i.putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1);
     i.putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
     i.putExtra(android.speech.RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,RATE);
     new Thread(()->writeReplay(pipe[1],replay),"oxe-command-audio").start();
    }
    commandRecognizer.startListening(i);
  }catch(RuntimeException | java.io.IOException failure){
    if(replay!=null)java.util.Arrays.fill(replay,(short)0);
    if(commandRecognizer!=null)finishBackgroundCommand("অফলাইন ভয়েস চালু হয়নি");
    else {detected("ডাক শুনেছে · ভয়েস চালু হয়নি");main.postDelayed(this::startWorker,700);}
  }
 }
 private static final java.util.regex.Pattern REPLAY_PREFIX=java.util.regex.Pattern.compile(
  "(?iu)^(?:hey|হেই|হে)[\\s,;:]+(?:oxe|oxy|akshi|অক্ষি|অক্ষী|অক্সি|অক্সী)[\\s,;:]+");
 private static void writeReplay(android.os.ParcelFileDescriptor output,short[] audio){
  byte[] pcm=new byte[audio.length*2];
  try(java.io.OutputStream out=new android.os.ParcelFileDescriptor.AutoCloseOutputStream(output)){
   for(int n=0;n<audio.length;n++){pcm[2*n]=(byte)audio[n];pcm[2*n+1]=(byte)(audio[n]>>>8);}
   out.write(pcm);
  }catch(java.io.IOException ignored){}finally{java.util.Arrays.fill(audio,(short)0);java.util.Arrays.fill(pcm,(byte)0);}
 }
 private void clearCommand(){
  if(commandInput!=null){try{commandInput.close();}catch(java.io.IOException ignored){}commandInput=null;}
  if(commandTimeout!=null){main.removeCallbacks(commandTimeout);commandTimeout=null;}
  android.speech.SpeechRecognizer current=commandRecognizer;commandRecognizer=null;
  if(current!=null){try{current.cancel();}catch(RuntimeException ignored){}current.destroy();}
 }
 private void finishBackgroundCommand(String message){
  if(commandRecognizer==null)return;
  clearCommand();
  if(active){if(message!=null)detected(message);main.postDelayed(this::startWorker,700);}
 }
 private String runOnlySafeCommand(String text){
  Commands.Command c=Commands.parse(text);
  try{
   switch(c.kind){
    case TORCH_ON:case TORCH_OFF:
     android.hardware.camera2.CameraManager cm=getSystemService(android.hardware.camera2.CameraManager.class);
     boolean on=c.kind==Commands.Kind.TORCH_ON;
     for(String id:cm.getCameraIdList()){
      if(Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE))){
       cm.setTorchMode(id,on);return on?"টর্চ চালু":"টর্চ বন্ধ";
      }
     }
     return "টর্চ পাওয়া যায়নি";
    case UP:case DOWN:case LEFT:case RIGHT:
     android.app.KeyguardManager lock=getSystemService(android.app.KeyguardManager.class);
     if(lock!=null&&lock.isKeyguardLocked())return "স্ক্রল হয়নি · স্ক্রিন লক";
     SwipeService gestures=SwipeService.current;
     return gestures!=null&&gestures.swipe(c.kind)?"স্ক্রল নির্দেশ পাঠানো হয়েছে":"স্ক্রলের জন্য OXE Gestures চালু করতে হবে";
    case OPEN:return offerApp(c.arg)?null:"অ্যাপের নাম নিশ্চিত করা যায়নি";
    case SEARCH:case DIAL:return "এই কাজের আগে OXE-তে নির্দেশ নিশ্চিত করতে হবে";
    case NO_ACTION:return "কোনো কাজ করা হয়নি";
    default:return "ব্যাকগ্রাউন্ডে এই নির্দেশটি চালু নেই";
   }
  }catch(Exception notAvailable){return "এই অবস্থায় ফোন নির্দেশটি চালাতে দেয়নি";}
 }
 private void copyDir(String path,File out,int depth) throws java.io.IOException{
  if(depth>8||!active)throw new java.io.IOException("model cancelled");
  String[] children=getAssets().list(path);
  if(children!=null&&children.length>0){
   if(!out.isDirectory()&&!out.mkdirs())throw new java.io.IOException("model directory");
   for(String child:children)copyDir(path+"/"+child,new File(out,child),depth+1);
   return;
  }
  try(InputStream in=getAssets().open(path);FileOutputStream file=new FileOutputStream(out)){
   byte[] bytes=new byte[16384];int n;
   while(active&&(n=in.read(bytes))!=-1)file.write(bytes,0,n);
   if(!active)throw new java.io.IOException("model cancelled");
  }
 }
 private boolean offerApp(String name){
  String normalized=AppNameMatcher.normalize(name);
  String pkg=null;
  if(normalized.matches("youtube|ইউটিউব"))pkg="com.google.android.youtube";
  else if(normalized.matches("whatsapp|হোয়াটসঅ্যাপ|হোয়াটসঅ্যাপ|ওয়াটসঅ্যাপ"))pkg="com.whatsapp";
  else if(normalized.matches("facebook|ফেসবুক"))pkg="com.facebook.katana";
  else if(normalized.matches("messenger|মেসেঞ্জার"))pkg="com.facebook.orca";
  PackageManager manager=getPackageManager();
  if(pkg==null){
    Intent list=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    for(android.content.pm.ResolveInfo item:manager.queryIntentActivities(list,0)){
      if(item.activityInfo==null||!item.activityInfo.exported||getPackageName().equals(item.activityInfo.packageName))continue;
      CharSequence label=item.loadLabel(manager);
      if(label!=null&&AppNameMatcher.normalize(label.toString()).equals(normalized)){
        String target=item.activityInfo.packageName;
        if(pkg!=null&&!pkg.equals(target))return false;
        pkg=target;
      }
    }
  }
  if(pkg==null||pkg.equals(getPackageName()))return false;
  Intent launch=manager.getLaunchIntentForPackage(pkg);
  if(launch==null)return false;
  CharSequence label=name;
  try{label=manager.getApplicationLabel(manager.getApplicationInfo(pkg,0));}
  catch(PackageManager.NameNotFoundException ignored){}
  PendingIntent open=PendingIntent.getActivity(this,120,launch,PendingIntent.FLAG_CANCEL_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  NotificationManager managerN=getSystemService(NotificationManager.class);
  if(managerN==null||!managerN.areNotificationsEnabled())return false;
  managerN.notify(HIT_ID,new Notification.Builder(this,HIT).setSmallIcon(android.R.drawable.ic_btn_speak_now)
    .setContentTitle("OXE · "+label+" খুলবেন?").setContentText("নির্দেশটা আবার বলতে হবে না। নিশ্চিত হলে খুলুন চাপুন।")
    .setContentIntent(open).addAction(new Notification.Action.Builder(null,"খুলুন",open).build())
    .setAutoCancel(true).setTimeoutAfter(12000).setVisibility(Notification.VISIBILITY_PRIVATE).build());
  return true;
 }
 @Override public void onDestroy(){
  active=false;running=false;main.removeCallbacksAndMessages(null);clearCommand();
  AudioRecord rec=current;if(rec!=null)try{rec.stop();}catch(RuntimeException ignored){}
  if(worker!=null)worker.interrupt();
  NotificationManager nm=getSystemService(NotificationManager.class);if(nm!=null)nm.cancel(HIT_ID);
  stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
 }
}