package in.namai.halolink;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The sound of one request: only that request, as a proper WAV file in a proper form. */
public class ClipTest {
 static int count;
 static void check(boolean ok,String why){count++;if(!ok)throw new AssertionError(why);}
 static byte[] piece(int n){return new byte[]{(byte)n,0};}
 public static void main(String[] a)throws Exception{
  Clip c=new Clip();check(c.take()==null,"Nothing yet");
  for(int i=0;i<100;i++)c.add(piece(i));c.begin();for(int i=100;i<120;i++)c.add(piece(i));
  byte[] s=c.take();check(s.length==2*54&&s[0]==66&&s[s.length-2]==119,"From two seconds before the first word to now: "+s.length);
  check(c.take()==null,"Handed over once");
  for(int i=0;i<5;i++)c.add(piece(i));c.begin();c.add(piece(5));s=c.take();check(s.length==12&&s[0]==0,"Never back into the last request");
  c.begin();for(int i=0;i<600;i++)c.add(piece(i));check(c.take()==null,"Too long: its beginning is gone");
  for(int i=0;i<600;i++)c.add(piece(i));c.begin();c.add(piece(1));check(c.take().length==70,"Works again after that");
  byte[] w=Clip.wav(new byte[]{1,2,3,4},16000);String head=new String(w,0,44,StandardCharsets.ISO_8859_1);
  check(w.length==48&&head.startsWith("RIFF")&&w[4]==40&&head.startsWith("WAVEfmt ",8)&&w[22]==1&&(w[24]&255|(w[25]&255)<<8)==16000&&w[34]==16&&head.startsWith("data",36)&&w[40]==4&&w[44]==1,"WAV header");
  String f=new String(Clip.form("E",Arrays.asList("model","m","prompt","a\r\nb<c>"),new byte[]{65}),StandardCharsets.UTF_8);
  check(f.equals("--E\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\nm\r\n--E\r\nContent-Disposition: form-data; name=\"prompt\"\r\n\r\na b c \r\n--E\r\nContent-Disposition: form-data; name=\"file\"; filename=\"request.wav\"\r\nContent-Type: audio/wav\r\n\r\nA\r\n--E--\r\n"),"Form: "+f);
  check(Clip.choose("order from svigdi","Order from Swiggy.").equals("Order from Swiggy"),"Better words");check(Clip.choose("open maps"," ").equals("open maps"),"Silence");check(Clip.choose("open maps",null).equals("open maps"),"Nothing");
  check(Clip.choose("reply to priya that the meeting has moved to thursday","Thank you").startsWith("reply"),"Not the same request");
  System.out.println(count+" request sound checks passed");
 }
}
