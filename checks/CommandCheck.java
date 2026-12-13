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
    System.out.println("12 command checks passed");
  }
}
