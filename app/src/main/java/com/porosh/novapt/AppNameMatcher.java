package com.porosh.novapt;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class AppNameMatcher {
 static final class Candidate {
  final String id,label;
  Candidate(String id,String label){this.id=id;this.label=label;}
 }
 static String normalize(String s){
  return Normalizer.normalize(s,Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
    .replaceAll("[^\\p{L}\\p{M}\\p{N}]+","");
 }
 static final class Match {
  final Candidate value; final float score;
  Match(Candidate v,float s){value=v;score=s;}
 }
 static List<Match> rank(String input,Collection<Candidate> candidates){
  final String query=normalize(input);final int n=query.codePointCount(0,query.length());
  List<Match> out=new ArrayList<>();
  if(n==0||n>64)return out;
  for(Candidate v:candidates){
    String label=normalize(v.label);int len=label.codePointCount(0,label.length());
    if(len==0||len>64)continue;
    int dist=distance(query,label), span=Math.max(len,n);
    float score=1.0f-(float)dist/span;
    if(dist==0 || (n>=4&&len>=4&&dist<=3&&score>=.68f))
      out.add(new Match(v,score));
  }
  out.sort(Comparator.<Match>comparingDouble(m->-m.score).thenComparing(m->m.value.label).thenComparing(m->m.value.id));
  return out;
 }
 static int confirmation(String utterance){
  String clean=normalize(utterance);
  if(clean.matches("হ্যাঁ|হ্যা|হাঁ|জি|জিহ্যাঁ|ঠিক|ঠিকআছে|yes|হ্যাঁখোলো"))return 1;
  if(clean.matches("না|জিনা|নাহ|no|খুলোনা|খুলবেনা"))return -1;
  return 0;
 }
 static boolean requiresConfirmation(boolean spoken,boolean crossScript,float score){
  return spoken || crossScript || score<1.0f;
 }
 static boolean canAutoOpen(List<Match> matches){
  if(matches.isEmpty())return false;
  float best=matches.get(0).score;
  return best>=.86f && (matches.size()==1 || best-matches.get(1).score>=.10f);
 }
 private static int distance(String a,String b){
  int[] x=a.codePoints().toArray(),y=b.codePoints().toArray();
  int[][] d=new int[x.length+1][y.length+1];
  for(int i=0;i<=x.length;i++)d[i][0]=i;
  for(int j=0;j<=y.length;j++)d[0][j]=j;
  for(int i=1;i<=x.length;i++)for(int j=1;j<=y.length;j++){
    d[i][j]=Math.min(Math.min(d[i-1][j]+1,d[i][j-1]+1),d[i-1][j-1]+(x[i-1]==y[j-1]?0:1));
    if(i>1&&j>1&&x[i-1]==y[j-2]&&x[i-2]==y[j-1])d[i][j]=Math.min(d[i][j],d[i-2][j-2]+1);
  }
  return d[x.length][y.length];
 }
}