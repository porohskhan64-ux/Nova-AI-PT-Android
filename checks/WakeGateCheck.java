package com.porosh.novapt;
final class WakeGateCheck {
 static void gate(String source,String expected){if(!WakeGate.fromRecognizer(source).equals(expected))throw new AssertionError(source);}
 public static void main(String[] args){
  gate("hey oh","hey o");gate("hey x e","hey x e");gate("hey o x e","hey o x e");
  gate("hey akshi","hey oxe");gate("hey","");gate("oxe","");gate("hey o e e","");
  gate("hey o oh","");gate("hey oxygen","");gate("hey no","");gate("hey oh [unk]","");
  gate("হেই অক্ষি","hey oxe");gate("hey অক্ষি","hey oxe");gate("অক্ষি","");gate("হেই","");
  System.out.println("15 streaming wake grammar checks passed");
 }
}