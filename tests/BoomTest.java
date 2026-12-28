package in.namai.halolink;

/** The start sound: deep, clean at both ends, never too loud. */
public class BoomTest {
 static int count;
 static void check(boolean ok,String why){count++;if(!ok)throw new AssertionError(why);}
 static double part(short[] s,double hz){double c=0,q=0;int n=s.length/2;for(int i=0;i<n;i++){double w=2*Math.PI*hz*i/Boom.RATE;c+=s[2*i]*Math.cos(w);q+=s[2*i]*Math.sin(w);}return Math.hypot(c,q)/n;}
 public static void main(String[] a){
  short[] s=Boom.make();int top=0,jump=0;for(int i=0;i<s.length;i++){top=Math.max(top,Math.abs(s[i]));if(i>1)jump=Math.max(jump,Math.abs(s[i]-s[i-2]));}
  check(s.length/2>Boom.RATE&&s.length/2<=Boom.RATE*5/4,"A little over a second");
  check(top>22000&&top<25000,"Full, with headroom: "+top);check(Math.abs(s[0])<20&&Math.abs(s[s.length-1])<20&&jump<5000,"No click: "+jump);
  double low=part(s,73.4)+part(s,146.8)+part(s,220),high=part(s,880)+part(s,1760)+part(s,3000);check(low>20*high,"Deep: "+low+" against "+high);
  check(part(s,146.8)+part(s,220)>200,"With overtones that a phone speaker can play");
  System.out.println(count+" sound checks passed");
 }
}
