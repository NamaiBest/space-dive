// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

/** Where the pill goes on any screen. Plain arithmetic in pixels, so it can be checked for phones that are not at hand. */
final class PillShape {
    /** Widths of the two buttons at the right end, in dp. */
    static final int STOP=43,MUTE=40;
    /** x, y and width of the closed pill, the height of its row, and how much text may open below it. */
    final int x,y,width,row,words;
    /**
     * glass: radius of the screen's corners. camera: left, top, right and bottom of a camera hole at the top centre, or null.
     * bar: height of the status bar.
     */
    PillShape(int w,int h,float density,float glass,int[] camera,int bar){
        int tall=camera==null?0:camera[3]-camera[1];
        row=Math.round(Math.max(39*density,Math.min(tall,56*density)));
        y=camera!=null?Math.max(Math.round(2*density),(camera[1]+camera[3])/2-row/2):bar+Math.round(6*density);
        // Far enough in that the pill's round end stays clear of the screen's own curve.
        float end=row/2f,gap=1.5f*density;int side=Math.round(10*density);
        while(side<w/4&&side<glass&&Math.hypot(Math.max(0,glass-side-end),Math.max(0,glass-y-end))+end>glass-gap)side++;
        width=Math.min(Math.round(430*density),w-side*2);
        x=(w-width)/2;
        // Tall phones have room for a long request. On its side, a phone has little.
        words=Math.max(row,Math.min(Math.round(h*.5f),h-y-row-Math.round(64*density)));
    }
    /**
     * Samsung scales the reported corner with the Display size setting, although the glass does not change:
     * an S23 whose panel curves at 108 px reports 95. Undo that using the panel's own density and resolution.
     */
    static float glass(float reported,int density,int panelDensity,int width,int panelWidth){
        if(reported<=0||density<=0||panelDensity<=0||panelWidth<=0)return reported;
        float scale=panelDensity*(width/(float)panelWidth)/density;
        return reported*Math.max(.7f,Math.min(1.6f,scale));
    }
}
