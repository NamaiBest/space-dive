// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
import java.util.regex.*;

/** A quote list and its product cards, never an order or pickup button. */
final class RideScreen {
    static final String PKG="com.ubercab";
    private static final Pattern PRICE=Pattern.compile("(?:₹|INR|US\\$|[$€£])\\s*[0-9]+(?:[.,][0-9]+)*");
    private static final Pattern ROW=Pattern.compile("(?i)^(?:(selected)\\s*[,·]\\s*)?(Go Sedan|UberXL|Uber Go(?: AC)?|Premier(?: AC)?|Uber Moto|Uber Auto|Uber Green|Go Priority)\\s*[,·]\\s*Fare\\s+");
    private static final Pattern DANGER=Pattern.compile("(?i)\\b(confirm|request|book|pay|order|reserve|schedule|choose|buy|accept|continue)\\b");
    private static final Pattern ETA=Pattern.compile("(?i)driver is (\\d+) minutes? away");
    static final class Card {
        String name, price, eta;
        boolean selected;
        AccessibilityNodeInfo option;
        String summary(){return name+" "+price+(eta.isEmpty()?"":" ("+eta+" min)");}
    }
    boolean heading,destination,invalid;
    int visited,window;
    String choose="";
    final List<Card> cards=new ArrayList<>();
    static String norm(String s){return s.replaceAll("[\\s\\p{Z}]+"," ").trim().toLowerCase(Locale.ROOT);}
    private static String str(CharSequence s){return s==null?"":s.toString().trim();}
    static RideScreen read(AccessibilityNodeInfo root,String requested){
        RideScreen q=new RideScreen();q.window=root.getWindowId();q.visit(root,norm(requested),0);
        return q;
    }
    private void visit(AccessibilityNodeInfo n,String match,int depth){
        if(n==null||n.isPassword()||n.isEditable()||n.getWindowId()!=window||!PKG.equals(str(n.getPackageName())))return;
        if(++visited>650 || depth>75){invalid=true;return;}
        if(n.isVisibleToUser()){
            String text=str(n.getText()), label=str(n.getContentDescription());
            if(text.equalsIgnoreCase("Choose a ride")||label.equalsIgnoreCase("Choose a ride"))heading=true;
            if(str(n.getViewIdResourceName()).endsWith(":id/map_marker_title") && norm(text).equals(match)) destination=true;
            if(text.startsWith("Choose ") && !text.equals("Choose a ride"))choose=text.substring(7).trim();
            String s=label.length()>text.length()?label:text;
            Matcher row=ROW.matcher(s),fare=PRICE.matcher(s);
            if(row.find()&&fare.find()&&!DANGER.matcher(s).find() && s.length()<=500){
                Card c=new Card();c.name=row.group(2);c.price=fare.group();
                Matcher eta=ETA.matcher(s);c.eta=eta.find()?eta.group(1):"";
                c.selected=row.group(1)!=null||n.isSelected();
                if(n.isEnabled()&&!DANGER.matcher(text+" "+label).find())c.option=n;
                cards.add(c);
            }
        }
        for(int i=0;i<n.getChildCount()&&!invalid;i++)visit(n.getChild(i),match,depth+1);
    }
    boolean ready(){return !invalid && heading && destination && !cards.isEmpty();}
    Card find(String tier){
        if(tier==null)return null;
        Card found=null;
        for(Card c:cards)if(c.name.replaceFirst(" AC$","").equalsIgnoreCase(tier)){
            if(found!=null)return null;
            found=c;
        }
        return found;
    }
    boolean selected(Card c){
        if(c==null||!ready()||!c.selected)return false;
        int marked=0;for(Card item:cards)if(item.selected)marked++;
        return marked==1 && (choose.isEmpty() || norm(choose).equals(norm(c.name)) ||
            norm(choose).equals(norm(c.name.replaceFirst(" AC$",""))));
    }
    // Uber may split a card into a fare label and a clickable view wrapping it.
    // Accept only an unlabelled, same-size direct wrapper with exactly one priced product.
    private int checked;
    private boolean safeContents(AccessibilityNodeInfo n,AccessibilityNodeInfo label,int depth){
        if(n==null||depth>12||++checked>54||n.getWindowId()!=window||!PKG.equals(str(n.getPackageName()))||
                n.isPassword()||n.isEditable()||n.isClickable())return false;
        if(n.equals(label))return true;
        String text=str(n.getText())+" "+str(n.getContentDescription());
        if(DANGER.matcher(text).find()||text.contains(",Fare")||ROW.matcher(text.trim()).find())return false;
        for(int k=0;k<n.getChildCount();k++)if(!safeContents(n.getChild(k),label,depth+1))return false;
        return true;
    }
    private AccessibilityNodeInfo control(AccessibilityNodeInfo n){
        if(n.isClickable())return n;
        AccessibilityNodeInfo p=n.getParent();
        if(p==null||!p.refresh()||p.isPassword()||p.isEditable()||p.isSelected()||!p.isEnabled()||
                !p.isClickable()||!p.isVisibleToUser()||p.getWindowId()!=window||!PKG.equals(str(p.getPackageName()))||
                !str(p.getText()).isEmpty()||!str(p.getContentDescription()).isEmpty()||
                !"android.view.View".equals(str(p.getClassName()))||p.getChildCount()>4)return null;
        Rect wrap=new Rect(),label=new Rect();p.getBoundsInScreen(wrap);n.getBoundsInScreen(label);
        if(label.isEmpty()||!wrap.equals(label))return null;
        int matches=0;checked=0;
        for(int i=0;i<p.getChildCount();i++){
            AccessibilityNodeInfo c=p.getChild(i);
            if(n.equals(c))matches++;
            if(!safeContents(c,n,0))return null;
        }
        return matches==1?p:null;
    }
    boolean select(Card card){
        if(!ready() || card==null || card.selected || card.option==null || find(card.name.replaceFirst(" AC$",""))!=card)return false;
        AccessibilityNodeInfo n=card.option;
        if(!n.refresh()||n.isPassword()||n.isEditable()||!n.isVisibleToUser()||!n.isEnabled()||n.isSelected()
            ||n.getWindowId()!=window||!PKG.equals(str(n.getPackageName())))return false;
        String desc=str(n.getContentDescription()),text=str(n.getText());
        String v=desc.length()>text.length()?desc:text;
        Matcher m=ROW.matcher(v),price=PRICE.matcher(v);
        if(!m.find()||m.group(1)!=null||!m.group(2).equals(card.name)||!price.find()||!price.group().equals(card.price)
            ||DANGER.matcher(desc+" "+text).find())return false;
        AccessibilityNodeInfo button=control(n);
        return button!=null && button.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }
    String summary(String where,String requested){
        StringBuilder b=new StringBuilder("Uber shows ").append(where).append(". ");
        Card chosen=find(requested);
        if(requested!=null)b.append(selected(chosen)?chosen.name+" is selected. ":"Could not verify "+requested+" as selected. ");
        b.append("Visible quotes: ");
        for(int j=0;j<Math.min(8,cards.size());j++){if(j>0)b.append(", ");b.append(cards.get(j).summary());}
        return b.append(". Stopped at the fare list. No ride requested.").toString();
    }
}
