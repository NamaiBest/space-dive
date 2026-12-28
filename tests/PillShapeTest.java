// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/** The pill on phones of other sizes. Corner and camera values for phones other than the S23 are estimates. */
public class PillShapeTest {
    static int count;
    static void ok(boolean b,String why){count++;if(!b)throw new AssertionError(why);}
    static void fits(String phone,int w,int h,float d,float glass,int[] cam,int bar){
        PillShape p=new PillShape(w,h,d,glass,cam,bar);String at=phone+" "+p.x+","+p.y+" "+p.width+"x"+p.row+" words "+p.words;
        ok(Math.abs(p.x*2+p.width-w)<=1,"Centred: "+at);ok(p.x>=0&&p.y>=0,"On the screen: "+at);
        ok(p.width<=Math.round(430*d)&&p.width>=Math.min(w*.7f,429*d),"Width: "+at);
        // The round end stays inside the curve of the glass at every angle.
        float r=p.row/2f,cx=p.x+r,cy=p.y+r;
        boolean clear=true;
        for(int a=180;a<=270;a++){
            double x=cx+r*Math.cos(Math.toRadians(a)),y=cy+r*Math.sin(Math.toRadians(a));
            if(x<glass&&y<glass)clear&=Math.hypot(glass-x,glass-y)<=glass-d;
        }
        ok(clear,"Clear of the corner: "+at);
        if(cam!=null){ok(cam[0]>p.x+60*d&&cam[2]<p.x+p.width-(PillShape.STOP+PillShape.MUTE+50)*d,"Room beside the camera for words and two buttons: "+at);ok(p.y<=(cam[1]+cam[3])/2&&p.y+p.row>=(cam[1]+cam[3])/2+r/2,"Camera inside the row: "+at);}
        else ok(p.y>=bar,"Below the status bar: "+at);
        ok(p.y+p.row+p.words+18*d<h,"Open pill stays on the screen: "+at);if(h>w)ok(p.words>=h*.35f,"Room for a long request: "+at);
    }
    public static void main(String[] a){
        fits("S23",1080,2340,2.625f,108,new int[]{510,0,570,98},98);fits("S23 default size",1080,2340,3,108,new int[]{510,0,570,98},98);fits("S23 largest size",1080,2340,3.5f,108,new int[]{510,0,570,98},98);
        for(float d:new float[]{3.1f,3.5f,3.75f,4.2f})fits("S25 Ultra 1440",1440,3120,d,90,new int[]{672,0,768,130},130);
        for(float d:new float[]{2.3f,2.625f,2.8125f,3.2f})fits("S25 Ultra 1080",1080,2340,d,68,new int[]{504,0,576,98},98);
        for(float g:new float[]{0,40,150,220})fits("Corner "+g,1440,3120,3.5f,g,new int[]{672,0,768,130},130);
        fits("No camera hole",1080,2400,2.75f,100,null,90);fits("Small phone",720,1280,2,0,null,48);fits("Tablet",1600,2560,2,30,null,48);
        fits("On its side",2340,1080,2.625f,108,null,63);fits("Ultra on its side",3120,1440,3.5f,90,null,84);fits("Fold",1968,2184,2.625f,60,null,90);
        float s=PillShape.glass(95,420,480,1080,1080);ok(s>108&&s<109,"S23 with a smaller display size: "+s);
        ok(PillShape.glass(108,480,480,1080,1080)==108,"S23 as sold");ok(Math.abs(PillShape.glass(66,450,600,1080,1440)-66)<.01f,"Lower resolution setting");ok(PillShape.glass(0,420,480,1080,1080)==0&&PillShape.glass(80,420,0,1080,1080)==80,"Unknown values");
        System.out.println(count+" pill size checks passed");
    }
}
