// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import java.util.ArrayList;
import java.util.List;

/**
 * The pill on named phones, upright and on their side, at the usual and a larger display size.
 * Resolutions are the published ones. Densities are the usual defaults as far as known. Corner radius, camera position
 * and status bar height are ASSUMED for every phone except the Galaxy S23, so a pass is arithmetic and not a test on that phone.
 */
public class DeviceMatrixTest {
    static final class Phone {
        final String name,maker;final int w,h,dpi,corner,bar;final int[] cam;
        /** hole: width of the camera hole at the top centre in pixels, or 0 for none there. It reaches down to the end of the status bar. */
        Phone(String name,String maker,int w,int h,int dpi,int corner,int bar,int hole){
            this.name=name;this.maker=maker;this.w=w;this.h=h;this.dpi=dpi;this.corner=corner;this.bar=bar;
            cam=hole==0?null:new int[]{(w-hole)/2,0,(w+hole)/2,bar};
        }
        /** Android stops enlarging when the short side would be under 320 dp. */
        int larger(){return Math.max(dpi,Math.min(Math.round(dpi*1.17f),Math.min(w,h)/2));}
    }
    static final Phone[] PHONES={
        new Phone("Galaxy S23","samsung",1080,2340,480,108,98,60),new Phone("Galaxy S24","samsung",1080,2340,480,112,98,60),
        new Phone("Galaxy S25","samsung",1080,2340,480,112,98,60),new Phone("Galaxy S25 Ultra","samsung",1440,3120,600,90,130,96),
        new Phone("Galaxy S26 class","samsung",1080,2340,480,116,100,60),new Phone("Galaxy A15 (notch)","samsung",1080,2340,450,70,90,130),
        new Phone("Galaxy A16 (notch)","samsung",1080,2340,450,70,90,130),new Phone("Galaxy A55","samsung",1080,2340,450,90,95,64),
        new Phone("Z Flip6 inner","samsung",1080,2640,480,100,110,70),new Phone("Z Flip7 inner","samsung",1080,2520,480,110,110,70),
        new Phone("Z Fold5 cover","samsung",904,2316,420,60,86,62),new Phone("Z Fold6 cover","samsung",968,2376,420,60,90,64),
        new Phone("Z Fold7 cover","samsung",1080,2520,480,90,100,66),
        // The inner cameras are to the right of the centre, so for the pill there is none.
        new Phone("Z Fold5 inner","samsung",1812,2176,420,50,84,0),new Phone("Z Fold6 inner","samsung",1856,2160,420,50,84,0),new Phone("Z Fold7 inner","samsung",1968,2184,420,60,90,0),
        new Phone("Pixel 7a","Google",1080,2400,420,60,118,70),new Phone("Pixel 8","Google",1080,2400,420,102,132,80),
        new Phone("Pixel 9","Google",1080,2424,420,130,142,90),new Phone("Pixel 9 Pro XL","Google",1344,2992,480,170,170,110),
        new Phone("Pixel 10 Pro","Google",1280,2856,480,165,165,108),new Phone("Pixel Fold inner","Google",1840,2208,420,55,84,0),
        new Phone("OnePlus 12","OnePlus",1440,3168,640,150,140,90),new Phone("OnePlus 13","OnePlus",1440,3168,640,150,140,90),
        new Phone("Xiaomi 14","Xiaomi",1200,2670,480,140,120,70),new Phone("Xiaomi 15","Xiaomi",1200,2670,480,140,120,70),
        new Phone("Redmi Note 13","Xiaomi",1080,2400,440,90,96,64),new Phone("Vivo V30","vivo",1260,2800,480,110,115,70),
        new Phone("Oppo Reno 12","OPPO",1080,2412,480,100,100,64),new Phone("Motorola Edge 50","motorola",1220,2712,450,110,110,70),
        new Phone("Moto G (720p)","motorola",720,1600,280,45,64,48),new Phone("Nothing Phone (2)","Nothing",1080,2412,420,120,108,70),
        new Phone("Xperia 1 V (21:9)","Sony",1644,3840,640,0,96,0),new Phone("Small phone 360x640dp","generic",720,1280,320,0,48,0),
        new Phone("Galaxy Tab A9 (8.7 in)","samsung",800,1340,213,20,32,0),new Phone("8 in tablet 600x960dp","generic",1200,1920,320,30,48,0),
    };
    static int count;
    static final List<String> wrong=new ArrayList<>();
    static void ok(boolean b,String why){count++;if(!b)wrong.add(why);}
    static void check(Phone f,boolean side,int dpi){
        int w=side?f.h:f.w,h=side?f.w:f.h,bar=side?Math.round(28*dpi/160f):f.bar;
        // On its side the camera is at the left edge, where the pill does not go.
        int[] cam=side?null:f.cam;float d=dpi/160f;
        PillShape p=new PillShape(w,h,d,f.corner,cam,bar);
        int right=p.x+p.width,bottom=p.y+p.row;
        String at=f.name+(side?" on its side":"")+" at "+dpi+" dpi: "+p.x+","+p.y+" "+p.width+"x"+p.row+" words "+p.words;
        ok(p.x>=9*d&&p.y>=0&&right<=w&&bottom+p.words+18*d<=h,"On the screen with a margin, also when open: "+at);
        ok(Math.abs(p.x*2+p.width-w)<=1&&p.width<=Math.round(430*d),"Centred and not too wide: "+at);
        ok(p.row>=Math.round(39*d)&&p.words>=p.row,"Tall enough to read: "+at);
        // Neither round end, nor the red button inside the right one, touches the curve of the glass.
        float r=p.row/2f;boolean clear=true;
        for(int a=180;a<=270;a++){
            double x=p.x+r+r*Math.cos(Math.toRadians(a)),y=p.y+r+r*Math.sin(Math.toRadians(a));
            if(x<f.corner&&y<f.corner)clear&=Math.hypot(f.corner-x,f.corner-y)<=f.corner-d;
        }
        ok(clear,"Clear of the corners: "+at);
        if(cam==null)ok(p.y>=bar,"Below the status bar: "+at);
        else{
            // 16.5 dp from the mute button's right side to its middle, 13.5 dp radius. See HaloOverlay.Round.
            float mute=right-(PillShape.STOP+16.5f+13.5f)*d;
            ok(cam[2]<mute,"Mute and stop clear of the camera: "+at);
            // The least there is today, on the narrowest covers with a larger display size. "Listening" needs about 54 dp there, so it is shortened.
            ok(cam[0]-p.x-45*d>=80*d&&right-(PillShape.STOP+PillShape.MUTE+5)*d-cam[2]>=40*d,"Room for words on both sides: "+at);
            ok(p.y<=(cam[1]+cam[3])/2&&bottom>=(cam[1]+cam[3])/2,"The camera is in the row: "+at);
        }
    }
    public static void main(String[] a){
        for(Phone f:PHONES)for(boolean side:new boolean[]{false,true}){check(f,side,f.dpi);if(f.larger()!=f.dpi)check(f,side,f.larger());}
        if(!wrong.isEmpty())throw new AssertionError(wrong.size()+" of "+count+" failed:\n"+String.join("\n",wrong));
        System.out.println(count+" device size checks passed on "+PHONES.length+" screen sizes");
    }
}
