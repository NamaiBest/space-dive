// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Listens from start() until stop(), only after the person starts Skydive. Android ends a session at every pause,
 * so the next one begins at once. Uses the on-device recognizer, so audio is not sent anywhere. Main thread only.
 */
final class Ear {
    interface Heard {
        /** Everything said since the last pause. ended: that pause has come, and the next words start again from nothing. */
        void words(String text,boolean ended);
        /** Listening has stopped, and why. */
        void trouble(String problem);
    }
    private final Handler clock=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private Heard heard;
    private int failures,run;
    /** Some phones refuse to start the same recognizer twice. Then each session gets a new one. */
    private boolean once,reused;
    private long began;
    private String language,last="";
    static int lastError;

    static boolean allowed(Context c){return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
    static boolean available(Context c){return Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(c);}
    boolean open(){return heard!=null;}
    void stop(){run++;heard=null;last="";release();}
    private void release(){
        SpeechRecognizer r=recognizer;recognizer=null;
        if(r!=null){r.cancel();r.destroy();}
    }
    private void trouble(String why){Heard h=heard;stop();if(h!=null)h.trouble(why);}
    void start(Context c,Heard heard){
        stop();this.heard=heard;failures=0;
        if(language==null)language=Locale.getDefault().toLanguageTag();
        listen(c);
    }
    private void again(Context c,long delay){
        int mine=run;
        if(delay==0)listen(c);else clock.postDelayed(()->{if(mine==run&&heard!=null)listen(c);},delay);
    }
    private void listen(Context c){
        if(!allowed(c)){trouble("Microphone access is off. Open Space Dive to turn it on.");return;}
        if(Build.VERSION.SDK_INT<31||!available(c)){trouble("This phone has no on-device speech recognition.");return;}
        // The same recognizer starts again much faster than a new one, so fewer words fall into the gap.
        reused=recognizer!=null&&!once;
        if(once)release();
        if(recognizer==null){recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(c);recognizer.setRecognitionListener(new Session(c,recognizer));}
        last="";began=SystemClock.elapsedRealtime();
        recognizer.startListening(ask());
    }
    private Intent ask(){
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,language)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,2500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,2500L);
    }
    private final class Session implements RecognitionListener {
        private final Context c;private final SpeechRecognizer r;
        Session(Context c,SpeechRecognizer r){this.c=c;this.r=r;}
        private boolean mine(){return recognizer==r&&heard!=null;}
        /** Hand over what was heard, then carry on unless that ended the listening. */
        private void ended(String s,long delay){
            int now=run;failures=0;
            if(!s.isEmpty())heard.words(s,true);
            if(now==run&&heard!=null)again(c,delay);
        }
        @Override public void onPartialResults(Bundle b){String s=text(b);if(mine()&&!s.isEmpty()){last=s;heard.words(s,false);}}
        @Override public void onResults(Bundle b){if(mine()){String s=text(b);ended(s.isEmpty()?last:s,0);}}
        @Override public void onError(int code){
            if(!mine())return;
            lastError=code;
            if(code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){
                // Silence, or it gave up on the ending. Words heard before that still count.
                boolean quick=last.isEmpty()&&SystemClock.elapsedRealtime()-began<400;
                if(!quick){ended(last,0);return;}
                if(++failures<8){again(c,300);return;}
                trouble("Speech recognition isn’t responding.");return;
            }
            if(code==SpeechRecognizer.ERROR_RECOGNIZER_BUSY||code==SpeechRecognizer.ERROR_CLIENT||code==11){
                // It can still be closing an earlier session. Start over with a new one.
                String s=last;last="";
                if(!s.isEmpty()){int now=run;heard.words(s,true);if(now!=run||heard==null)return;}
                release();
                if(reused&&failures==0){once=true;failures++;again(c,150);return;}
                if(++failures<5){again(c,350);return;}
            }
            String why;
            switch(code){
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:why="Microphone access is off. Open Space Dive to turn it on.";break;
                case SpeechRecognizer.ERROR_AUDIO:why="Another app is using the microphone.";break;
                case 12:case 13: // Language not supported, or its model is not on the phone yet.
                    if(Build.VERSION.SDK_INT>=33)try{r.triggerModelDownload(ask());}catch(RuntimeException ignored){}
                    // Regional English models are often missing where US English is present.
                    if(language.startsWith("en")&&!language.equals("en-US")){language="en-US";release();again(c,0);return;}
                    why=Build.VERSION.SDK_INT>=33?"Android is getting the speech model for your language. Try again in a minute."
                        :"The speech model for your language is missing. Add it in your phone’s settings for offline speech recognition.";break;
                default:why="Speech recognition stopped (code "+code+").";
            }
            trouble(why);
        }
        @Override public void onReadyForSpeech(Bundle b){}
        @Override public void onBeginningOfSpeech(){}
        @Override public void onRmsChanged(float v){}
        @Override public void onBufferReceived(byte[] b){}
        @Override public void onEndOfSpeech(){}
        @Override public void onEvent(int t,Bundle b){}
    }
    private static String text(Bundle b){
        ArrayList<String> all=b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return all==null||all.isEmpty()||all.get(0)==null?"":all.get(0).trim();
    }
}
