package com.porosh.novapt;
import java.util.Arrays;
import java.util.List;
final class AppNameCheck {
 static AppNameMatcher.Candidate label(String k,String n){return new AppNameMatcher.Candidate(k,n);}
 static void test(boolean v){if(!v)throw new AssertionError("Name match expectation failed");}
 public static void main(String[] args){
  List<AppNameMatcher.Candidate> sample=Arrays.asList(label("wh","WhatsApp"),label("mess","Messenger"),label("yu","YouTube"),label("bc","বাংলা ক্যালেন্ডার"));
  var a=AppNameMatcher.rank("WatsApp",sample);
  test(a.get(0).value.id.equals("wh")&&AppNameMatcher.canAutoOpen(a));
  test(AppNameMatcher.canAutoOpen(AppNameMatcher.rank("বাংলা ক্যালেন্ডার",sample)));
  test(AppNameMatcher.rank("GPS",sample).isEmpty());
  test(AppNameMatcher.rank("unknown thing",sample).isEmpty());
  var dup=AppNameMatcher.rank("Metro",Arrays.asList(label("m1","Metro"),label("m2","Metro")));
  test(dup.size()==2&&!AppNameMatcher.canAutoOpen(dup));
  var near=AppNameMatcher.rank("Notes",Arrays.asList(label("n1","Nopes"),label("n2","Nones")));
  test(near.size()==2&&!AppNameMatcher.canAutoOpen(near));
  test(AppNameMatcher.confirmation("হ্যাঁ!")==1);
  test(AppNameMatcher.confirmation("না।")==-1);
  test(AppNameMatcher.confirmation("জানি না")==0);
  test(AppNameMatcher.requiresConfirmation(true,false,1.0f));
  test(!AppNameMatcher.requiresConfirmation(false,false,1.0f));
  test(AppNameMatcher.requiresConfirmation(false,true,1.0f));
  test(AppNameMatcher.requiresConfirmation(false,false,.87f));
  System.out.println("13 app name and voice confirmation checks passed");
 }
}