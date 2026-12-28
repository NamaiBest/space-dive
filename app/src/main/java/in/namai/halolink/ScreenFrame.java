// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/** One reading of the app in front: numbered controls and visible text. No pixels and no password contents.
 * On a split screen it also holds the app beside it, and the numbers run on from one half to the other.
 * Kinds: tap, type, scroll and slide can be used. whole is the app's part of the screen. secret is a field for the person. read and off are information. */
final class ScreenFrame {
    static final int IME_ENTER=0x01020054,MAX_NODES=1800,MAX_ITEMS=170;
    static final class Item {
        final String kind,label,id,pkg;final Rect bounds=new Rect();final AccessibilityNodeInfo node;
        /** Halo could not name this control, so pressing it is always the person's decision. */
        boolean unnamed,toggle,flip;
        String state="";
        Item(String k,String s,AccessibilityNodeInfo n){kind=k;label=s;node=n;pkg=str(n.getPackageName());id=str(n.getViewIdResourceName());n.getBoundsInScreen(bounds);}
        boolean same(Item b){return pkg.equals(b.pkg)&&kind.equals(b.kind)&&label.equals(b.label)&&id.equals(b.id);}
    }
    final ArrayList<Item> items=new ArrayList<>();
    final String pkg;
    final int window;
    /** What the person calls this app. */
    String name="";
    /** The app in the other half of a split screen, or null. hidden: that half is private or a system window, and was not read. */
    ScreenFrame other;
    /** For a swipe or a zoom on no control in particular. */
    final Item whole;
    boolean hidden;
    private final Rect screen=new Rect();
    private int count;
    private String near="";
    private Rect nearAt=new Rect();
    ScreenFrame(AccessibilityNodeInfo n,String app){pkg=app;window=n.getWindowId();n.getBoundsInScreen(screen);whole=new Item("whole","the screen",n);visit(n,"",0);}
    /** Do these windows share no part of the screen? Something lying over an app is not beside it. */
    static boolean apart(AccessibilityNodeInfo a,AccessibilityNodeInfo b){
        Rect r=rect(a),s=rect(b);
        return !r.isEmpty()&&!s.isEmpty()&&(r.bottom<=s.top||s.bottom<=r.top||r.right<=s.left||s.right<=r.left);
    }
    /** The half this control belongs to. */
    ScreenFrame of(Item i){return other!=null&&other.pkg.equals(i.pkg)?other:this;}
    private boolean above(){return screen.top!=other.screen.top?screen.top<other.screen.top:screen.left<other.screen.left;}
    /** Upper or left half first, so the numbers and the signature do not depend on which half was used last. */
    private ScreenFrame upper(){return other==null||above()?this:other;}
    private ScreenFrame lower(){return other==null?null:above()?other:this;}
    private String half(ScreenFrame f){
        boolean stacked=screen.top!=other.screen.top;
        return "["+(f==upper()?stacked?"Top":"Left":stacked?"Bottom":"Right")+" half: "+f.name+(f==this?", in use":"")+"]\n";
    }
    private static String str(CharSequence s){return s==null?"":s.toString().trim();}
    private static String cut(String s,int max){return s.length()<=max?s:s.substring(0,max-1).trim()+"…";}
    private static String own(AccessibilityNodeInfo n){
        if(n.isPassword()||n.isEditable())return "";
        String s=str(n.getContentDescription());if(s.isEmpty())s=str(n.getText());return s.isEmpty()?extra(n):s;
    }
    /** From Android 16, Chrome puts the names of a page's checkboxes and options here. */
    private static String extra(AccessibilityNodeInfo n){return Build.VERSION.SDK_INT>=36?str(n.getSupplementalDescription()):"";}
    /** "app:id/compose_button" reads as "compose button". */
    private static String named(AccessibilityNodeInfo n){
        String s=str(n.getViewIdResourceName());s=s.substring(s.lastIndexOf('/')+1).replaceAll("([a-z])([A-Z])","$1 $2").replaceAll("[^A-Za-z]+"," ").trim();
        return s.length()<3||s.length()>40?"":s.toLowerCase(Locale.ROOT);
    }
    /** A row's words, without the names of separate buttons inside it. */
    private void inside(AccessibilityNodeInfo n,StringBuilder out,int depth){
        for(int i=0;i<n.getChildCount()&&out.length()<150&&depth<7;i++){
            AccessibilityNodeInfo c=n.getChild(i);
            if(c==null||!c.isVisibleToUser()||c.isEditable()||c.isPassword()||c.isClickable()||!pkg.equals(str(c.getPackageName())))continue;
            String s=own(c);
            if(!s.isEmpty()&&out.indexOf(s)<0)out.append(out.length()==0?"":" · ").append(s);
            if(s.isEmpty()||str(c.getContentDescription()).isEmpty())inside(c,out,depth+1);
        }
    }
    /** The switch that pressing this flips. In Settings the row is pressed, and the switch inside it only shows the state. */
    private AccessibilityNodeInfo knob(AccessibilityNodeInfo n,int depth){
        if(n.isCheckable())return n;
        for(int i=0;i<n.getChildCount()&&depth<7;i++){
            AccessibilityNodeInfo c=n.getChild(i);
            if(c==null||!c.isVisibleToUser()||c.isClickable()||!pkg.equals(str(c.getPackageName())))continue;
            c=knob(c,depth+1);if(c!=null)return c;
        }
        return null;
    }
    private String caption(AccessibilityNodeInfo n){
        String s=own(n);
        if(s.isEmpty()){StringBuilder b=new StringBuilder();inside(n,b,0);s=b.toString();}
        return cut(s.replaceAll("\\s+"," "),160);
    }
    private String field(AccessibilityNodeInfo n){
        String s=str(n.getHintText());
        if(s.isEmpty()&&n.isShowingHintText())s=str(n.getText());
        if(s.isEmpty())s=str(n.getContentDescription());
        if(s.isEmpty())s=extra(n);
        if(s.isEmpty()&&n.getLabeledBy()!=null)s=own(n.getLabeledBy());
        if(s.isEmpty()&&beside(rect(n)))s=near;
        if(s.isEmpty())s=named(n);
        return s.isEmpty()?"Text field":cut(s.replaceAll("\\s+"," "),100);
    }
    /** The last text read is this field's label only if it sits just above it or on the same line. */
    private boolean beside(Rect f){
        return !near.isEmpty()&&nearAt.top<=f.centerY()&&f.top-nearAt.bottom<screen.height()/20&&nearAt.left<f.right&&nearAt.right>screen.left;
    }
    private static String value(AccessibilityNodeInfo n){return n.isPassword()||n.isShowingHintText()?"":str(n.getText());}
    private static boolean secret(AccessibilityNodeInfo n,String label){
        if(n.isPassword())return true;
        for(String s:new String[]{label,str(n.getHintText()),str(n.getContentDescription()),extra(n),named(n)})if(Guard.secret(s))return true;
        return false;
    }
    /** Names in an app's own code that a person could judge. "fab" or "btn primary" is not one. */
    private static final java.util.regex.Pattern PLAIN=java.util.regex.Pattern.compile("\\b(?:back|up|close|menu|more|overflow|search|filter|sort|nav\\w*|tab|home|scroll|expand|collapse|play|pause|next|previous|compose|refresh|settings|profile|avatar|image|photo|camera|mic\\w*|voice|emoji)\\b");
    private Item add(String kind,String label,AccessibilityNodeInfo n){Item i=new Item(kind,label,n);items.add(i);return i;}
    private String place(Rect r){
        String y=r.centerY()<screen.top+screen.height()/3?"top":r.centerY()>screen.top+screen.height()*2/3?"bottom":"middle";
        return y+(r.centerX()<screen.left+screen.width()/3?" left":r.centerX()>screen.left+screen.width()*2/3?" right":"");
    }
    private void visit(AccessibilityNodeInfo n,String row,int depth){
        if(n==null||n.getWindowId()!=window||!pkg.equals(str(n.getPackageName()))||depth>90||++count>MAX_NODES||items.size()>=MAX_ITEMS)return;
        boolean seen=n.isVisibleToUser();
        if(n.isEditable()||n.isPassword()){
            if(seen){
                String label=field(n);
                if(secret(n,label)||beside(rect(n))&&Guard.secret(near))add("secret",label,n);
                else if(n.isEnabled()){Item i=add("type",label,n);String v=value(n);i.state=v.isEmpty()?" (empty)":" = \""+cut(Guard.clean(v),200)+"\"";}
                near="";
            }
            return;
        }
        if(seen){
            AccessibilityNodeInfo.RangeInfo range=n.getRangeInfo();
            boolean slides=range!=null&&n.isEnabled()&&range.getMax()>range.getMin()&&can(n,AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
            if(slides){
                String label=caption(n);if(label.isEmpty())label=beside(rect(n))?near:named(n);
                add("slide",label.isEmpty()?"slider "+place(rect(n)):label,n).state=" = "+Math.round((range.getCurrent()-range.getMin())*100/(range.getMax()-range.getMin()))+"%";
            }
            boolean press=!slides&&(n.isClickable()||n.isCheckable());
            if(press){
                String label=caption(n);Rect r=new Rect();n.getBoundsInScreen(r);
                boolean big=(long)r.width()*r.height()>(long)screen.width()*screen.height()*2/5,unnamed=false;
                if(label.isEmpty()&&!big){
                    label=named(n);
                    // "switch widget" says nothing about what the switch does, which can be a site's access to the camera.
                    boolean blank=label.matches("(?:switch|toggle)(?: (?:widget|container|button|compat|view|bar|thumb))?");
                    if(!label.isEmpty()&&!blank&&!PLAIN.matcher(label).find())unnamed=true;
                    if(label.isEmpty()||blank){unnamed=true;label="unnamed "+(blank?"switch":"button")+" ("+place(r)+")";}
                }
                if(!label.isEmpty()&&!r.isEmpty()){
                    Item i=add(n.isEnabled()?"tap":"off",label,n);i.unnamed=unnamed;AccessibilityNodeInfo knob=knob(n,0);i.toggle=knob!=null;i.flip=knob!=null&&str(knob.getClassName()).contains("Switch");
                    i.state=(knob!=null?knob.isChecked()?" (on)":" (off)":"")+(n.isSelected()?" (selected)":"");
                    row=label;
                }
            }else if(!slides){
                String s=cut(own(n).replaceAll("\\s+"," "),260);
                if(!s.isEmpty()){
                    if(!row.contains(cut(s,60)))add("read",s,n).state=n.isSelected()?" (selected)":"";
                    if(s.length()<=80){near=s;nearAt=rect(n);}
                }
            }
            if(n.isScrollable())add("scroll","scroll area "+place(rect(n)),n);
        }
        for(int j=0;j<n.getChildCount();j++)visit(n.getChild(j),row,depth+1);
    }
    private static boolean can(AccessibilityNodeInfo n,AccessibilityNodeInfo.AccessibilityAction a){return n.getActionList().contains(a);}
    /** Does the nearest thing that scrolls here turn sideways, like pages or a row of cards? Then a swipe across it only looks further. */
    boolean sideways(Item i){
        for(AccessibilityNodeInfo n=i.node;n!=null;n=n.getParent())if(n.isScrollable())
            return can(n,AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT)||can(n,AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT)||str(n.getClassName()).matches(".*(?:ViewPager|HorizontalScrollView).*");
        return false;
    }
    private static Rect rect(AccessibilityNodeInfo n){Rect r=new Rect();n.getBoundsInScreen(r);return r;}
    int usable(){int k=other==null?0:other.usable();for(Item i:items)if(!i.kind.equals("read")&&!i.kind.equals("off"))k++;return k;}
    /** What the planner sees. */
    String describe(){
        ScreenFrame a=upper(),b=lower();
        String s=b==null?a.rows(0,11000):half(a)+a.rows(0,7000)+half(b)+b.rows(a.items.size(),7000);
        return hidden?s+"[Another part of the screen shows something Space Dive does not read]\n":s;
    }
    private String rows(int from,int max){
        StringBuilder out=new StringBuilder();
        for(int i=0;i<items.size()&&out.length()<max;i++){
            Item x=items.get(i);out.append(from+i).append(' ').append(x.kind).append(' ').append(Guard.clean(x.label)).append(x.state.replace('\n',' ')).append('\n');
        }
        return out.toString();
    }
    /** Changes whenever something visible changes, including text hidden from the planner. Never leaves the phone. */
    String signature(){return other==null?sign():upper().sign()+"\n"+lower().sign();}
    private String sign(){
        StringBuilder out=new StringBuilder(pkg).append(window);
        for(Item x:items){out.append('\n').append(x.kind).append(x.label).append(x.state).append(x.bounds.top);if(x.kind.equals("type"))out.append(value(x.node).hashCode());}
        return out.toString();
    }
    /** The same control in this newer frame. Same-named controls are told apart by position. */
    Item match(Item old){
        if(!pkg.equals(old.pkg))return other==null?null:other.match(old);
        if(old.kind.equals("whole"))return whole;
        Item only=null,exact=null;int n=0;
        for(Item i:items)if(old.same(i)){n++;only=i;if(i.bounds.equals(old.bounds)){if(exact!=null)return null;exact=i;}}
        if(exact!=null||n==1)return exact!=null?exact:only;
        // An address bar or chat box can change its name once it holds text. It is still the same field.
        if(n==0&&old.kind.equals("type"))for(Item i:items)if(i.kind.equals("type")&&(!old.id.isEmpty()?old.id.equals(i.id):i.id.isEmpty()&&i.bounds.equals(old.bounds))){
            if(only!=null)return null;only=i;
        }
        return n==0?only:null;
    }
    /** Is this part of a web page? A page can imitate a permission question. */
    boolean web(Item i){
        AccessibilityNodeInfo n=i.node;
        for(int k=0;n!=null&&k<60;k++,n=n.getParent())if(str(n.getClassName()).contains("WebView"))return true;
        return false;
    }
    /** What an approval was about: whose page this is, what its fields hold, and which of several buttons with one name it was. */
    String around(Item chosen){
        ScreenFrame f=of(chosen);Item at=f.match(chosen);StringBuilder out=new StringBuilder(f.pkg);String last="";boolean first=true;int same=0;
        for(Item i:f.items)if(at!=null&&i.same(at))same++;
        for(Item i:f.items){
            if(i.kind.equals("type"))out.append('\n').append(value(i.node));
            if(i.kind.equals("read")){if(first)out.append('\n').append(i.label);first=false;last=i.label;}
            if(i==at&&same>1)out.append('\n').append(last);
        }
        return out.toString();
    }
    Item get(int i){
        ScreenFrame a=upper(),b=lower();int n=a.items.size();
        return i<0?null:i<n?a.items.get(i):b!=null&&i-n<b.items.size()?b.items.get(i-n):null;
    }
    /** Still there, still in this window, and not a password. */
    private boolean live(Item i){
        AccessibilityNodeInfo n=i.node;
        return (i==whole||items.contains(i))&&n.refresh()&&n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&pkg.equals(str(n.getPackageName()))&&n.getWindowId()==window;
    }
    /** What a finger put down at this point would be on, in this half of the screen. */
    List<Item> under(int x,int y){
        List<Item> all=new ArrayList<>();
        for(Item i:items)if(!i.kind.equals("scroll")&&i.bounds.contains(x,y))all.add(i);
        return all;
    }
    /** Where a real touch may land for this item: its place right now, within its own app. Null if it is gone. */
    Rect spot(Item i){
        if(other!=null&&(i==other.whole||other.items.contains(i)))return other.spot(i);
        if(!live(i))return null;
        Rect r=rect(i.node);
        return r.intersect(screen)?r:null;
    }
    boolean apply(Item chosen,String verb,String value){
        if(chosen!=null&&other!=null&&(chosen==other.whole||other.items.contains(chosen)))return other.apply(chosen,verb,value);
        if(chosen==null||!live(chosen))return false;
        AccessibilityNodeInfo n=chosen.node;
        switch(verb){
            case "hold":{
                // The words of a chat message are inside the row that can be held.
                long most=(long)screen.width()*screen.height()/2;
                for(int k=0;n!=null&&k<8;k++,n=n.getParent()){
                    Rect r=rect(n);if((long)r.width()*r.height()>most||!pkg.equals(str(n.getPackageName())))return false;
                    if(n.isLongClickable())return n.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK);
                    if(n.isClickable())return false;
                }
                return false;
            }
            case "slide":{
                AccessibilityNodeInfo.RangeInfo range=n.getRangeInfo();
                if(!chosen.kind.equals("slide")||range==null)return false;
                Bundle b=new Bundle();b.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,range.getMin()+(range.getMax()-range.getMin())*Integer.parseInt(value)/100);
                return n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(),b);
            }
            case "tap":return chosen.kind.equals("tap")&&!n.isEditable()&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            case "scroll":
                if("left".equals(value)||"right".equals(value)){
                    AccessibilityNodeInfo.AccessibilityAction a=value.equals("left")?AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT:AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT;
                    return chosen.kind.equals("scroll")&&can(n,a)&&n.performAction(a.getId());
                }
                return chosen.kind.equals("scroll")&&n.performAction("up".equals(value)
                ?AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD:AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
            case "type":case "enter":
                if(!chosen.kind.equals("type")||!n.isEditable()||secret(n,chosen.label))return false;
                // An unfocused field can be filled without the keyboard opening over the rest of a form. Address and search bars need focus.
                boolean focus=verb.equals("enter")||Guard.search(chosen.label+" "+chosen.id);
                if(focus&&!n.isFocused())n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
                if(verb.equals("enter"))return Build.VERSION.SDK_INT>=30&&n.performAction(IME_ENTER);
                Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
                if(n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b))return true;
                return !focus&&n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)&&n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b);
        }
        return false;
    }
}
