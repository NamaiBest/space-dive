// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;
import android.content.*;
import android.content.pm.*;
import java.util.*;
import java.util.regex.*;
/** Launcher activities only. The list stays on the phone. */
final class PhoneCatalog {
    final String name,pkg;
    final ComponentName component;
    final Pattern mention;
    PhoneCatalog(String n,ActivityInfo a){
        name=n;pkg=a.packageName;component=new ComponentName(pkg,a.name);
        // Speech writes "LinkedIn" as "linked in" and "WhatsApp" as "what's app".
        StringBuilder b=new StringBuilder();
        for(String part:name.split("(?<=\\p{Ll})(?=\\p{Lu})|\\s+"))b.append(b.length()==0?"":" ?").append(Pattern.quote(part));
        mention=Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])"+b+"(?![\\p{L}\\p{N}])");
    }
    private static volatile List<PhoneCatalog> apps=Collections.emptyList();
    private static volatile long loaded;
    private static volatile boolean warming;
    private static boolean old(long age){return loaded==0||android.os.SystemClock.elapsedRealtime()-loaded>age;}
    /** Reading labels can take seconds, so do it off the main thread while the person is still talking. */
    static void warm(Context c){
        if(warming||!old(45000))return;
        warming=true;
        new Thread(()->{try{load(c);}catch(RuntimeException ignored){}finally{warming=false;}},"Halo-apps").start();
    }
    /** The list from the last few minutes is used at once, while a newer one is read. */
    static List<PhoneCatalog> all(Context c){
        List<PhoneCatalog> now=apps;
        if(now.isEmpty()||old(600000))return load(c);
        if(old(60000))warm(c);
        return now;
    }
    private static synchronized List<PhoneCatalog> load(Context c){
        // Another thread may just have read it.
        if(!apps.isEmpty()&&!old(2000))return apps;
        List<PhoneCatalog> found=new ArrayList<>();
        PackageManager pm=c.getPackageManager();
        for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
            ActivityInfo a=r.activityInfo;
            // Android lists only entries that work now. "enabled" is just the default from the app's file: an app that
            // changes its icon, as LinkedIn does for New Year, runs from an entry whose default is off.
            if(a==null||!a.exported||a.packageName.equals(c.getPackageName()))continue;
            CharSequence label=r.loadLabel(pm);
            if(label==null)continue;
            String name=label.toString().trim();
            if(name.isEmpty()||name.length()>70||name.contains("\n"))continue;
            found.add(new PhoneCatalog(name,a));
        }
        Collections.sort(found,(a,b)->a.name.compareToIgnoreCase(b.name));
        apps=Collections.unmodifiableList(found);
        loaded=android.os.SystemClock.elapsedRealtime();
        return apps;
    }
    static String direct(String prompt){
        Matcher m=DIRECT.matcher(prompt.trim());
        return m.matches()?m.group(1):null;
    }
    private static final String OPEN="(?iu)"+Control.LEAD+"(?:launch|open(?: up)?|start|run|bring up|pull up|go to|switch to|take me to|show me) (?:the |my )?(.{1,70}?)(?: app(?:lication)?)?(?: (?:on|in) (?:my|this|the) phone)?";
    private static final Pattern DIRECT=Pattern.compile(OPEN+Control.TAIL),FIRST=Pattern.compile(OPEN+"(?:,| and| then|, and| and then) .+");
    /** The app in "open LinkedIn and look for jobs". */
    static String first(String prompt){
        Matcher m=FIRST.matcher(prompt.trim());
        return m.matches()?m.group(1):null;
    }
    /** The app that a sentence still being spoken opens, or null while that is not certain. wait: how long the words must stay the same first. */
    static final class Lead {final PhoneCatalog app;final long wait;Lead(PhoneCatalog a,long w){app=a;wait=w;}}
    static Lead lead(Context c,String text){
        String rest=Speech.opening(text);
        if(rest==null)return null;
        String[] words=rest.split(" ");
        for(int n=Math.min(5,words.length);n>0;n--){
            StringBuilder b=new StringBuilder();for(int i=0;i<n;i++)b.append(i==0?"":" ").append(words[i]);
            String name=b.toString();boolean closed=name.matches(".*[,.]$");name=name.replaceAll("[,.!?]+$","");
            PhoneCatalog a=installed(c,name);
            if(a==null)continue;
            if(n<words.length)return closed||Speech.follows(words[n])?new Lead(a,0):null;
            // "Uber" may still become "Uber Eats". One or two letters may still become anything.
            String key=plain(name);boolean longer=key.length()<3;
            for(PhoneCatalog o:all(c))longer|=!o.pkg.equals(a.pkg)&&plain(o.name).startsWith(key);
            return new Lead(a,longer?800:250);
        }
        return null;
    }
    static PhoneCatalog find(Context c,String prompt,boolean exact){
        // In a sentence, the app mentioned first is where the task starts. "Work Calendar" beats "Calendar".
        PhoneCatalog best=null;boolean ambiguous=false;int from=0,reach=0;
        if(!exact)prompt=prompt.replaceAll("['’]","");
        for(PhoneCatalog a:all(c)){
            Matcher m=exact||a.name.length()<3?null:a.mention.matcher(prompt);
            if(exact?!a.name.equalsIgnoreCase(prompt):m==null||!m.find())continue;
            int at=m==null?0:m.start(),end=m==null?a.name.length():m.end();
            if(best==null||end<=from||at<=from&&end>=reach&&end-at>reach-from){best=a;from=at;reach=end;ambiguous=false;}
            else if(at==from&&end==reach&&!best.pkg.equals(a.pkg))ambiguous=true;
        }
        return ambiguous?null:best;
    }
    private static final Pattern MAKER=Pattern.compile("(?iu)^(google|samsung|microsoft) (?=\\S)");
    private static boolean by(String maker,String pkg){return pkg.contains(maker)||maker.equals("samsung")&&pkg.startsWith("com.sec.");}
    /** Letters and digits only, so "linked in" is "LinkedIn". */
    private static String plain(String s){return Speech.plain(s);}
    private static final String[][] SHORT={{"insta","Instagram"},{"ig","Instagram"},{"fb","Facebook"},{"twitter","X"},{"yt","YouTube"},{"gpt","ChatGPT"},{"playstore","Google Play Store"},{"appstore","Google Play Store"},{"googleplay","Google Play Store"}};
    /** What people call an app by its job, and Android's name for that job. */
    private static final String[][] JOBS={{"mail|email|emails|inbox","APP_EMAIL"},{"browser|webbrowser|internetbrowser","APP_BROWSER"},{"calendar","APP_CALENDAR"},{"contacts","APP_CONTACTS"},{"gallery|photos|pictures","APP_GALLERY"},
        {"maps|map","APP_MAPS"},{"messages|messaging|texts|sms","APP_MESSAGING"},{"music|musicplayer","APP_MUSIC"},{"calculator","APP_CALCULATOR"},{"phone|dialer|dialler","DIAL"}};
    /** The app this phone uses for a job, such as its default email app. */
    private static PhoneCatalog usual(Context c,String job){
        for(String[] j:JOBS)if(job.matches(j[0])){
            Intent i=j[1].equals("DIAL")?new Intent(Intent.ACTION_DIAL):Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,"android.intent.category."+j[1]);
            ResolveInfo r=c.getPackageManager().resolveActivity(i,PackageManager.MATCH_DEFAULT_ONLY);
            return r==null||r.activityInfo==null?null:owner(c,r.activityInfo.packageName);
        }
        return null;
    }
    static boolean browser(Context c,String pkg){
        Intent page=new Intent(Intent.ACTION_VIEW,android.net.Uri.fromParts("https","",null)).addCategory(Intent.CATEGORY_BROWSABLE);
        for(ResolveInfo r:c.getPackageManager().queryIntentActivities(page,PackageManager.MATCH_ALL))if(r.activityInfo!=null&&r.activityInfo.packageName.equals(pkg))return true;
        return false;
    }
    /** Exactly this app. "Google Maps" may be installed as "Maps", and two apps may both be called "Messages". */
    static PhoneCatalog installed(Context c,String name){
        name=name.trim();
        Matcher m=MAKER.matcher(name);String maker=m.find()?m.group(1).toLowerCase(Locale.ROOT):null,rest=maker==null?name:name.substring(m.end());
        List<PhoneCatalog> same=new ArrayList<>(),made=new ArrayList<>();
        for(PhoneCatalog a:all(c))if(a.name.equalsIgnoreCase(name))same.add(a);
        if(same.isEmpty()&&maker!=null)for(PhoneCatalog a:all(c))if(a.name.equalsIgnoreCase(rest)){same.add(a);if(by(maker,a.pkg))made.add(a);}
        if(!made.isEmpty())same=made;
        String key=plain(name);
        if(same.isEmpty()&&!key.isEmpty())for(PhoneCatalog a:all(c))if(plain(a.name).equals(key))same.add(a);
        if(same.isEmpty()){
            for(String[] s:SHORT)if(s[0].equals(key))for(PhoneCatalog a:all(c))if(a.name.equalsIgnoreCase(s[1])||s[1].equals("Google Play Store")&&a.pkg.equals("com.android.vending"))return a;
            return usual(c,key);
        }
        String sms=null;
        for(PhoneCatalog a:same)if(!a.pkg.equals(same.get(0).pkg)){sms=android.provider.Telephony.Sms.getDefaultSmsPackage(c);break;}
        boolean several=false;
        for(PhoneCatalog a:same){if(a.pkg.equals(sms))return a;several|=!a.pkg.equals(same.get(0).pkg);}
        if(!several)return same.get(0);
        PhoneCatalog usual=usual(c,key);
        if(usual!=null)for(PhoneCatalog a:same)if(a.pkg.equals(usual.pkg))return a;
        return null;
    }
    /** As installed, or the one app that sounds almost the same: "open linkdin". Only for a plain request to open something. */
    static PhoneCatalog heard(Context c,String name){
        PhoneCatalog a=installed(c,name);String key=plain(name);
        if(a!=null||key.length()<5)return a;
        int best=key.length()<8?2:3;boolean tie=false;
        for(PhoneCatalog b:all(c)){
            int d=apart(key,plain(b.name));
            if(d<best){best=d;a=b;tie=false;}else if(d==best&&a!=null&&!a.pkg.equals(b.pkg))tie=true;
        }
        return tie?null:a;
    }
    private static int apart(String a,String b){
        if(Math.abs(a.length()-b.length())>2)return 9;
        int[] row=new int[b.length()+1];for(int j=0;j<row.length;j++)row[j]=j;
        for(int i=1;i<=a.length();i++){
            int last=row[0];row[0]=i;
            for(int j=1;j<row.length;j++){int up=row[j];row[j]=Math.min(Math.min(up,row[j-1])+1,last+(a.charAt(i-1)==b.charAt(j-1)?0:1));last=up;}
        }
        return row[b.length()];
    }
    /** A few installed apps the planner may have meant. Two apps with one name are told apart by their maker. */
    static String similar(Context c,String name){
        List<String> out=new ArrayList<>();String key=plain(name);
        for(PhoneCatalog a:all(c)){
            boolean twin=false;for(PhoneCatalog b:all(c))twin|=b!=a&&b.name.equalsIgnoreCase(a.name)&&!b.pkg.equals(a.pkg);
            String full=a.name;if(twin)for(String m:new String[]{"google","samsung","microsoft"})if(by(m,a.pkg)&&!full.toLowerCase(Locale.ROOT).startsWith(m)){full=m.substring(0,1).toUpperCase(Locale.ROOT)+m.substring(1)+" "+full;break;}
            boolean near=key.length()>4&&apart(key,plain(a.name))<3;
            for(String w:name.split("\\s+"))near|=w.length()>2&&!MAKER.matcher(w+" x").find()&&(" "+a.name.toLowerCase(Locale.ROOT)+" ").contains(" "+w.toLowerCase(Locale.ROOT)+" ");
            if(near&&!out.contains(full)&&out.size()<5)out.add(full);
        }
        return String.join(", ",out);
    }
    /** An app name proposed by the planner: exact, or the only app whose name contains it. */
    static PhoneCatalog named(Context c,String name){
        // "Swiggy | Zomato" means whichever is installed.
        if(name.contains("|")){for(String s:name.split("\\|")){PhoneCatalog a=s.trim().isEmpty()?null:named(c,s);if(a!=null)return a;}return null;}
        name=name.trim();
        PhoneCatalog exact=installed(c,name);
        if(exact!=null||name.length()<3)return exact;
        Pattern part=Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])"+Pattern.quote(name)+"(?![\\p{L}\\p{N}])");
        PhoneCatalog only=null;
        for(PhoneCatalog a:all(c))if(part.matcher(a.name).find()){if(only!=null)return null;only=a;}
        // "Google Chrome" for an app that is installed as "Chrome".
        return only!=null?only:find(c,name,false);
    }
    static PhoneCatalog owner(Context c,String pkg){
        for(PhoneCatalog a:all(c))if(a.pkg.equals(pkg))return a;
        return null;
    }
    boolean launch(Context c){
        try{
            c.startActivity(Intent.makeMainActivity(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;
        }catch(RuntimeException moved){
            // The app changed its icon since the list was read.
            loaded=0;
            try{
                Intent now=c.getPackageManager().getLaunchIntentForPackage(pkg);
                if(now==null)return false;
                c.startActivity(now.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;
            }catch(RuntimeException unavailable){return false;}
        }
    }
}
