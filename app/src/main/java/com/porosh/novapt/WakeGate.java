package com.porosh.novapt;
import java.util.Locale;

final class WakeGate {
 private WakeGate(){}
 static String fromRecognizer(String transcript){
  if(transcript==null)return "";
  String t=transcript.toLowerCase(Locale.ROOT).trim();
  String bangla=t.replaceAll("\\s+", " ");
  if("হেই অক্ষি".equals(bangla)||"hey অক্ষি".equals(bangla))return "hey oxe";
  if(t.isEmpty()||t.contains("[unk]")||!t.matches("[a-z ]+"))return "";
  String[] words=t.split(" +");
  if(words.length<2||words.length>4||!"hey".equals(words[0]))return "";
  // Speech engines may spell the whole spoken app name as "oxy".
  if(words.length==2&&("oxe".equals(words[1])||"oxy".equals(words[1])||"akshi".equals(words[1])))return "hey oxe";
  StringBuilder canonical=new StringBuilder("hey");int mask=0;
  for(int n=1;n<words.length;n++){
   int code;char ch;
   switch(words[n]){
    case "o":case "oh":code=1;ch='o';break;
    case "x":case "ex":code=2;ch='x';break;
    case "e":code=4;ch='e';break;
    default:return "";
   }
   if((mask&code)!=0)return "";
   mask|=code;canonical.append(' ').append(ch);
  }
  return canonical.toString();
 }
}