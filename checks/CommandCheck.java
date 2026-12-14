package com.porosh.novapt;
final class CommandCheck {
  static void expect(String s, Commands.Kind k, String arg) {
    Commands.Command c=Commands.parse(s);
    if(c.kind!=k||!c.arg.equals(arg))throw new AssertionError(s+": "+c.kind+" / "+c.arg);
  }
  static void replay(String s, Commands.Kind k,String arg){
    Commands.Command c=Commands.parseReplay(s);
    if(c.kind!=k||!c.arg.equals(arg))throw new AssertionError(s+": "+c.kind+" / "+c.arg);
  }
  public static void main(String[] args) {
    expect("হেই অক্ষি",Commands.Kind.WAKE,"");
    expect("হেই অক্ষি টর্চ অন করো",Commands.Kind.TORCH_ON,"");
    expect("টর্চ বন্ধ করো",Commands.Kind.TORCH_OFF,"");
    expect("হোয়াটসঅ্যাপ চালু করো",Commands.Kind.OPEN,"হোয়াটসঅ্যাপ");
    expect("ডায়ালারে যাও",Commands.Kind.DIAL,"");
    expect("এই নম্বর ডায়াল করো ০১৭১২৩৪৫৬৭৮",Commands.Kind.DIAL,"01712345678");
    expect("স্ক্রল আপ করো",Commands.Kind.UP,"");
    expect("রিলস স্ক্রল করো",Commands.Kind.DOWN,"");
    expect("বামে যাও",Commands.Kind.LEFT,"");
    expect("ডানে যাও",Commands.Kind.RIGHT,"");
    expect("ইউটিউব এ গান সার্চ করো",Commands.Kind.SEARCH,"ইউটিউব");
    expect("আমার সব ডেটা মুছে দাও",Commands.Kind.UNKNOWN,"");
    expect("এই অ্যাপটা বন্ধ করো",Commands.Kind.HOME,"");
    expect("হোম স্ক্রিনে যাও",Commands.Kind.HOME,"");
    expect("এআইকে জিজ্ঞেস করো বাংলাদেশের রাজধানী কী",Commands.Kind.ASK,"বাংলাদেশের রাজধানী কী");
    expect("হেই অক্ষি ইউটিউবটা open করো",Commands.Kind.OPEN,"ইউটিউব");
    expect("হেই অক্ষি WhatsApp টা open করো",Commands.Kind.OPEN,"whatsapp");
    expect("ফ্ল্যাশ লাইট অন করো",Commands.Kind.TORCH_ON,"");
    expect("টর্চটা নিভাও",Commands.Kind.TORCH_OFF,"");
    expect("টর্চ অন কোরো না",Commands.Kind.NO_ACTION,"");
    expect("ইউটিউব খুলে দিও না",Commands.Kind.NO_ACTION,"");
    expect("আগের ভিডিও স্ক্রল করো",Commands.Kind.UP,"");
    expect("অক্ষি",Commands.Kind.UNKNOWN,"");
    expect("OXE",Commands.Kind.UNKNOWN,"");
    expect("হেই অক্সি",Commands.Kind.WAKE,"");
    expect("হেই",Commands.Kind.UNKNOWN,"");
    expect("oxygen",Commands.Kind.UNKNOWN,"");
    expect("অক্ষি দিয়ে কী হয়",Commands.Kind.UNKNOWN,"");
    expect("Hey O",Commands.Kind.WAKE,"");
    expect("Hey X",Commands.Kind.WAKE,"");
    expect("Hey E",Commands.Kind.WAKE,"");
    expect("হেই ও",Commands.Kind.WAKE,"");
    expect("হেই ই",Commands.Kind.WAKE,"");
    expect("হেই এক্স ই",Commands.Kind.WAKE,"");
    expect("Hey O X E",Commands.Kind.WAKE,"");
    expect("Hey O X E YouTube open করো",Commands.Kind.OPEN,"youtube");
    expect("Hey oxygen",Commands.Kind.UNKNOWN,"");
    expect("X",Commands.Kind.UNKNOWN,"");
    expect("হেই ই-ই",Commands.Kind.NO_ACTION,"");
    expect("OXEE",Commands.Kind.UNKNOWN,"");
    expect("Hey EE",Commands.Kind.UNKNOWN,"");
    expect("Hey E E",Commands.Kind.NO_ACTION,"");
    expect("হেই ও এক্স ই",Commands.Kind.WAKE,"");
    expect("হেই OXE",Commands.Kind.WAKE,"");
    replay("হেই ও এক্স ই ইউটিউবটা খুলে দাও",Commands.Kind.OPEN,"ইউটিউব");
    replay("Hey O X E open YouTube",Commands.Kind.OPEN,"youtube");
    replay("Hey X open YouTube",Commands.Kind.OPEN,"youtube");
    replay("হেই অক্ষি টর্চ অন করো",Commands.Kind.TORCH_ON,"");
    replay("হেই অক্ষি টর্চ অন কোরো না",Commands.Kind.NO_ACTION,"");
    replay("হেই অক্ষি",Commands.Kind.NO_ACTION,"");
    replay("open YouTube",Commands.Kind.NO_ACTION,"");
    replay("Hey oxygen open YouTube",Commands.Kind.NO_ACTION,"");
    replay("Hey O X E E open YouTube",Commands.Kind.NO_ACTION,"");
    replay("Hey E E open YouTube",Commands.Kind.NO_ACTION,"");
    replay("Hey O Hey X open YouTube",Commands.Kind.NO_ACTION,"");
    System.out.println("55 command and replay checks passed");
  }
}
