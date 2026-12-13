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
  // Fragments only count after a deliberate greeting and must be whole tokens.
  private static final String WAKE_PART="(?:o|x|e|ও|এক্স|ই)";
  private static final Pattern PARTIAL_WAKE=Pattern.compile(
    "^(?:hey|হেই|হে)(?:\\s+|\\s*[,;:]\\s*)"
    + "("+WAKE_PART+"(?:[\\s,;:/-]+"+WAKE_PART+"){0,2})(?=$|[\\s,;:])");
  static Command parse(String s){
    String n=digits(s).toLowerCase(Locale.ROOT).replaceAll("[।!?]+"," ").replaceAll("\\s+"," ").trim();
    Matcher fragment=PARTIAL_WAKE.matcher(n);
    if(fragment.find()){
      int seen=0;
      for(String part:fragment.group(1).split("[\\s,;:/-]+")){
        int bit=part.equals("o")||part.equals("ও")?1:part.equals("x")||part.equals("এক্স")?2:4;
        if((seen&bit)!=0)return of(Kind.NO_ACTION);
        seen|=bit;
      }
      String rest=n.substring(fragment.end()).replaceFirst("^[\\s,;:]+","").trim();
      if(rest.isEmpty())return of(Kind.WAKE);
      n=rest;
    }
    if(n.matches("(?:(?:hey|হেই|হে)\\s+)?(?:oxe|অক্ষি|অক্ষী|অক্সি|অক্সী)"))return of(Kind.WAKE);
    n=n.replaceFirst("^(?:(?:hey|হেই|হে)\\s+)?(?:oxe|অক্ষি|অক্ষী|অক্সি|অক্সী)\\s*[,;:]?\\s+","");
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
