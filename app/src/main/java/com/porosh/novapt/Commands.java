package com.porosh.novapt;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Commands {
  enum Kind { WAKE, OPEN, SEARCH, HOME, ASK, NO_ACTION, DIAL, TORCH_ON, TORCH_OFF, UP, DOWN, LEFT, RIGHT, UNKNOWN }
  static final class Command {
    final Kind kind; final String arg, extra;
    Command(Kind kind,String arg,String extra){this.kind=kind;this.arg=arg;this.extra=extra;}
  }
  static Command of(Kind k){return new Command(k,"","");}
  static String digits(String s){StringBuilder b=new StringBuilder();for(char c:s.toCharArray()){int d=Character.digit(c,10);b.append(d>=0?(char)('0'+d):c);}return b.toString();}
  // Used for both live transcripts and buffered utterances; a replay requires this prefix.
  private static final String WAKE_PART="(?:o|oh|x|ex|e|ও|এক্স|ই)";
  private static final String SEPARATORS="[\\s,;:/-]";
  private static final Pattern PARTIAL_WAKE=Pattern.compile(
    "^(?:hey|হেই|হে)"+SEPARATORS+"+("+WAKE_PART+"(?:"+SEPARATORS+"+"+WAKE_PART+")*)(?=$|"+SEPARATORS+")");
  private static final Pattern FULL_WAKE=Pattern.compile(
    "^(?:hey|হেই|হে)"+SEPARATORS+"+(?:oxe|oxy|akshi|অক্ষি|অক্ষী|অক্সি|অক্সী)(?=$|"+SEPARATORS+")");
  private static String normalize(String s){
    return digits(s).toLowerCase(Locale.ROOT).replaceAll("[।!?]+"," ").replaceAll("\\s+"," ").trim();
  }
  // null = unrecognized prefix, -1 = invalid or repeated letter sequence.
  private static Integer wakeEnd(String n){
    Matcher p=PARTIAL_WAKE.matcher(n);
    if(p.find()){
      int seen=0;
      for(String part:p.group(1).split(SEPARATORS+"+")){
        int bit=part.matches("o|oh|ও")?1:part.matches("x|ex|এক্স")?2:4;
        if((seen&bit)!=0)return -1;
        seen|=bit;
      }
      return p.end();
    }
    Matcher full=FULL_WAKE.matcher(n);
    return full.find()?Integer.valueOf(full.end()):null;
  }
  private static String afterWake(String n,int end){
    return n.substring(end).replaceFirst("^"+SEPARATORS+"+","").trim();
  }
  static Command parseReplay(String s){
    String n=normalize(s);
    Integer end=wakeEnd(n);
    if(end==null||end<0)return of(Kind.NO_ACTION);
    String tail=afterWake(n,end);
    if(tail.isEmpty()||wakeEnd(tail)!=null)return of(Kind.NO_ACTION);
    return parseNormalized(tail);
  }
  static Command parse(String s){
    String n=normalize(s);
    Integer end=wakeEnd(n);
    if(end!=null){
      if(end<0)return of(Kind.NO_ACTION);
      n=afterWake(n,end);
      if(n.isEmpty())return of(Kind.WAKE);
    }
    return parseNormalized(n);
  }
  private static Command parseNormalized(String n){
    Matcher ai=Pattern.compile("^(?:এআইকে জিজ্ঞেস করো|জেমিনিকে জিজ্ঞেস করো|gemini ask)\\s*[:,-]?\\s+(.+)$").matcher(n);
    if(ai.matches())return new Command(Kind.ASK,ai.group(1).trim(),"");
    if(n.matches(".*(?:করো না|কোরো না|করবেন না|করিস না|খুলো না|খুলবে না|খুলবেন না|খুলে দিও না|চালিও না|দিও না|যেও না|যাবে না|কর না|dont|don.t|do not).*"))return of(Kind.NO_ACTION);
    if(n.matches("(?:(?:বর্তমান|এই|আগের) )?(?:অ্যাপ(?:টা|টি)?|এপ(?:টা|টি)?) (?:বন্ধ করো|বন্ধ করে দাও|থেকে বের হও|বন্ধ কর|বন্ধ করে দিন)") ||
       n.matches("(?:হোম|হোম স্ক্রিন|হোমস্ক্রিন)(?:ে)? (?:যাও|ফিরে যাও|চলে যাও)") || n.equals("go home"))
       return of(Kind.HOME);
    Matcher search=Pattern.compile("^(.+?)(?:ের মধ্যে| এর মধ্যে| এ| তে|তে| এ গিয়ে| এ গিয়ে) (.+?) (?:সার্চ|খুঁজে|খুঁজ) (?:করো|কর|দাও)$").matcher(n);
    if(search.find())return new Command(Kind.SEARCH,search.group(1).trim(),search.group(2).trim());
    if(n.matches("^(?=.*(?:টর্চ|টচ|ফ্ল্যাশলাইট|ফ্ল্যাশ লাইট|ফ্ল্যাশ|torch|flashlight))(?=.*(?:বন্ধ|অফ|off|নেভাও|নিভাও|নিভিয়ে|নিভিয়ে)).*$"))return of(Kind.TORCH_OFF);
    if(n.matches("^(?=.*(?:টর্চ|টচ|ফ্ল্যাশলাইট|ফ্ল্যাশ লাইট|ফ্ল্যাশ|torch|flashlight))(?=.*(?:চালু|অন|\\bon\\b|জ্বালাও|জ্বালিয়ে|জ্বালিয়ে)).*$"))return of(Kind.TORCH_ON);
    if(n.matches("^(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll|যাও))(?=.*(?:বামে|বাঁয়ে|বাঁয়ে|left)).*$"))return of(Kind.LEFT);
    if(n.matches("^(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll|যাও))(?=.*(?:ডানে|right)).*$"))return of(Kind.RIGHT);
    if(n.matches("^(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll))(?=.*(?:উপরে|ওপরে|আগের|স্ক্রল আপ|scroll up)).*$"))return of(Kind.UP);
    if(n.matches("^(?=.*(?:রিলস|ভিডিও|স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll))(?=.*(?:স্ক্রল|স্লাইড|সোয়াইপ|সোয়াইপ|swipe|scroll|পরের)).*$"))return of(Kind.DOWN);
    if(n.matches("^(?=.*(?:ডায়াল|ডায়াল|কল|নাম্বার|নম্বর|dial|call)).*$")){
      Matcher m=Pattern.compile("(?<![0-9])\\+?[0-9][0-9 -]{1,27}[0-9](?![0-9])").matcher(n);
      String number=m.find()?m.group().replaceAll("[ -]",""):"";
      if(!number.isEmpty()||n.matches("(?:ফোন )?(?:ডায়ালার|ডায়ালার|dialer)(?: চালু করো| খুলে দাও| খোলো| এ যাও|ে যাও)?"))return new Command(Kind.DIAL,number,"");
      return of(Kind.UNKNOWN);
    }
    Matcher a=Pattern.compile("^(.+?)\\s+(?:অ্যাপ\\s+)?(?:খুলে দাও|খুলে দিও|খুলে দিন|খুলো|খোলো|খোল|ওপেন করো|ওপেন কর|ওপেন করে দাও|চালু করো|চালু কর|চালু করে দাও|open করো)$").matcher(n);
    if(a.find())return new Command(Kind.OPEN,cleanApp(a.group(1)),"");
    if(n.startsWith("open "))return new Command(Kind.OPEN,n.substring(5).trim(),"");
    return of(Kind.UNKNOWN);
  }
  private static String cleanApp(String name){
    String value=name.trim().replaceFirst(" +(?:অ্যাপটা|অ্যাপটি|অ্যাপ)$","");
    return value.replaceFirst("(?:টা|টি)$","").trim();
  }
}
