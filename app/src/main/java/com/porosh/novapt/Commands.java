package com.porosh.novapt;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Commands {
  enum Kind { WAKE, OPEN, SEARCH, HOME, ASK, DIAL, TORCH_ON, TORCH_OFF, UP, DOWN, LEFT, RIGHT, UNKNOWN }
  static final class Command {
    final Kind kind; final String arg, extra;
    Command(Kind kind,String arg,String extra){this.kind=kind;this.arg=arg;this.extra=extra;}
  }
  static Command of(Kind k){return new Command(k,"","");}
  static String digits(String s){StringBuilder b=new StringBuilder();for(char c:s.toCharArray()){int d=Character.digit(c,10);b.append(d>=0?(char)('0'+d):c);}return b.toString();}
  static Command parse(String s){
    String n=digits(s).toLowerCase(Locale.ROOT).replaceAll("[।!?]+"," ").replaceAll("\\s+"," ").trim();
    if(n.matches("(?:(?:hey|হেই|হে)\\s+)?(?:nova|নোভা|নভা)"))return of(Kind.WAKE);
    n=n.replaceFirst("^(?:(?:hey|হেই|হে)\\s+)?(?:nova|নোভা|নভা)\\s*[,;:]?\\s+","");
    Matcher ai=Pattern.compile("^(?:এআইকে জিজ্ঞেস করো|জেমিনিকে জিজ্ঞেস করো|gemini ask)\\s*[:,-]?\\s+(.+)$").matcher(n);
    if(ai.matches())return new Command(Kind.ASK,ai.group(1).trim(),"");
    if(n.matches("(?:(?:বর্তমান|এই|আগের) )?(?:অ্যাপ(?:টা|টি)?|এপ(?:টা|টি)?) (?:বন্ধ করো|বন্ধ করে দাও|থেকে বের হও|বন্ধ কর|বন্ধ করে দিন)") ||
       n.matches("(?:হোম|হোম স্ক্রিন|হোমস্ক্রিন)(?:ে)? (?:যাও|ফিরে যাও|চলে যাও)") || n.equals("go home"))
       return of(Kind.HOME);
    Matcher search=Pattern.compile("^(.+?)(?:ের মধ্যে| এর মধ্যে| এ| তে|তে| এ গিয়ে| এ গিয়ে) (.+?) (?:সার্চ|খুঁজে|খুঁজ) (?:করো|কর|দাও)$").matcher(n);
    if(search.find())return new Command(Kind.SEARCH,search.group(1).trim(),search.group(2).trim());
    if(n.matches("^(?=.*(?:টর্চ|টচ|torch|flashlight))(?=.*(?:বন্ধ|অফ|off|নেভাও)).*$"))return of(Kind.TORCH_OFF);
    if(n.matches("^(?=.*(?:টর্চ|টচ|torch|flashlight))(?=.*(?:চালু|অন|\\bon\\b|জ্বালাও)).*$"))return of(Kind.TORCH_ON);
    if(n.matches("^(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll|যাও))(?=.*(?:বামে|বাঁয়ে|বাঁয়ে|left)).*$"))return of(Kind.LEFT);
    if(n.matches("^(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll|যাও))(?=.*(?:ডানে|right)).*$"))return of(Kind.RIGHT);
    if(n.matches("^(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll))(?=.*(?:উপরে|ওপরে|স্ক্রল আপ|scroll up)).*$"))return of(Kind.UP);
    if(n.matches("^(?=.*(?:রিলস|ভিডিও|স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll))(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll|পরের)).*$"))return of(Kind.DOWN);
    if(n.matches("^(?=.*(?:ডায়াল|ডায়াল|কল|নাম্বার|নম্বর|dial|call)).*$")){
      Matcher m=Pattern.compile("(?<![0-9])\\+?[0-9][0-9 -]{1,27}[0-9](?![0-9])").matcher(n);
      String number=m.find()?m.group().replaceAll("[ -]",""):"";
      if(!number.isEmpty()||n.matches("(?:ফোন )?(?:ডায়ালার|ডায়ালার|dialer)(?: চালু করো| খুলে দাও| খোলো| এ যাও|ে যাও)?"))return new Command(Kind.DIAL,number,"");
      return of(Kind.UNKNOWN);
    }
    Matcher a=Pattern.compile("^(.+?)\\s+(?:অ্যাপ\\s+)?(?:খুলে দাও|খুলো|খোল|ওপেন করো|ওপেন কর|চালু করো|চালু কর|open করো)$").matcher(n);
    if(a.find())return new Command(Kind.OPEN,a.group(1).trim(),"");
    if(n.startsWith("open "))return new Command(Kind.OPEN,n.substring(5).trim(),"");
    return of(Kind.UNKNOWN);
  }
}
