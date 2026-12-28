package in.namai.halolink;
import java.util.*;

/** Personal details go in by placeholder and never leave the phone. */
public class FormTest {
 static int count;
 static void is(Object got,Object want){count++;if(!Objects.equals(got,want))throw new AssertionError("Wanted "+want+", got "+got);}
 public static void main(String[] a){
  Map<String,String> m=new HashMap<>();is(Form.slots(m).size(),0);is(Form.fill("{email}",m),null);is(Form.fill("hello {you}",m),"hello {you}");
  m.put("name","Asha Devi Rao");m.put("email","asha@example.com");m.put("phone","+91 98765 43210");m.put("birthday","05/11/1999");m.put("address","12 Lake $1 Road, Pune");
  is(Form.fill("{first_name}|{last_name}|{name}",m),"Asha Devi|Rao|Asha Devi Rao");is(Form.fill("{phone_short}",m),"9876543210");is(Form.fill("{phone}",m),"+91 98765 43210");
  is(Form.fill("{birth_day}-{birth_month}-{birth_year}",m),"05-11-1999");is(Form.fill("Ship to {address}.",m),"Ship to 12 Lake $1 Road, Pune.");
  is(Form.hide("Email = \"Asha@Example.com\", 12 Lake $1 Road, Pune, born 05/11/1999",m),"Email = \"{email}\", {address}, born {birthday}");is(Form.hide("Asha Devi Rao",m),"Asha Devi Rao");
  is(Form.asks("{email}"),true);is(Form.asks("{password}"),false);is(Form.asks("{card}"),false);
  m.put("birthday","5 November 1999");is(Form.fill("{birth_year}",m),null);is(Form.fill("{birthday}",m),"5 November 1999");m.put("name","Asha");is(Form.fill("{first_name}",m),"Asha");is(Form.fill("{last_name}",m),null);
  System.out.println(count+" form checks passed");
 }
}
