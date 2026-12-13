package com.porosh.novapt;
final class CommandCheck {
  static void expect(String s, Commands.Kind k, String arg) {
    Commands.Command c=Commands.parse(s);
    if(c.kind!=k||!c.arg.equals(arg))throw new AssertionError(s+": "+c.kind+" / "+c.arg);
  }
  public static void main(String[] args) {
    expect("হেই নোভা",Commands.Kind.WAKE,"");
    expect("হেই নোভা টর্চ অন করো",Commands.Kind.TORCH_ON,"");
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
    expect("দয়া করে ইউটিউবটা খুলে দাও",Commands.Kind.OPEN,"ইউটিউব");
    expect("হেই নোভা একটু জিমেইল অ্যাপটা খুলে দিন",Commands.Kind.OPEN,"জিমেইল");
    expect("ফ্ল্যাশ লাইট অন করো",Commands.Kind.TORCH_ON,"");
    expect("টর্চটা নিভাও",Commands.Kind.TORCH_OFF,"");
    expect("টর্চ অন কোরো না",Commands.Kind.NO_ACTION,"");
    expect("ইউটিউব খুলে দিও না",Commands.Kind.NO_ACTION,"");
    expect("আগের ভিডিও স্ক্রল করো",Commands.Kind.UP,"");
    System.out.println("22 command checks passed");
  }
}
