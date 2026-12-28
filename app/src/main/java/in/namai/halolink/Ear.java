// Copyright (C) 2026 Namai and the Space Dive contributors. SPDX-License-Identifier: GPL-3.0-only
package in.namai.halolink;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.LocaleList;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Listens from start() until stop(), only after the person starts Space Dive. The microphone stays open the whole
 * time, and its sound goes to the phone's own on-device recognizer, which can carry on across pauses. If that
 * recognizer ends anyway, a new one takes over the same recording. On Android 12, or if this phone keeps the
 * recording from Space Dive, the recognizer opens the microphone itself and starts again after every pause.
 * This class sends nothing. Main thread only.
 */
final class Ear {
    interface Heard {
        /** Everything said since the last pause. ended: that pause has come, and the next words start again from nothing. */
        void words(String text,boolean ended);
        /** Other ways the recognizer understood the sentence that ends next, the likeliest first. */
        default void guesses(List<String> others){}
        /** Listening has stopped, and why. */
        void trouble(String problem);
        /** How loud it is right now, from 0 to 1. Only for the light. */
        default void loud(float level){}
    }
    private final Handler clock=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private Heard heard;
    private int failures,run;
    /** Some phones refuse to start the same recognizer twice. Then each session gets a new one. */
    private boolean once,reused;
    /** The recording, or null when the recognizer uses the microphone itself. */
    private Mic mic;
    private boolean own;
    private ParcelFileDescriptor sound;
    private long began,fell;
    private String language,last="";
    static int lastError;

    static boolean allowed(Context c){return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;}
    static boolean available(Context c){return Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(c);}
    boolean open(){return heard!=null;}
    /** A new request begins with the word just heard. */
    void begin(){if(mic!=null&&mic.clip!=null)mic.clip.begin();}
    /** Its sound, or null if none is kept. */
    byte[] clip(){return mic==null||mic.clip==null?null:mic.clip.take();}
    void stop(){run++;heard=null;last="";release();shut();}
    private void release(){
        SpeechRecognizer r=recognizer;recognizer=null;
        if(mic!=null)mic.disconnect();
        if(r!=null){r.cancel();r.destroy();}
        handed();
    }
    private void shut(){Mic m=mic;mic=null;if(m!=null)m.close();}
    /** The recognizer has its own copy of the pipe by now. Ours would keep it open for ever. */
    private void handed(){
        ParcelFileDescriptor p=sound;sound=null;
        if(p!=null)try{p.close();}catch(IOException ignored){}
    }
    private void record(Context c){
        int mine=run;
        mic=new Mic(c,Voice.on(c),new Mic.Owner(){
            @Override public void loud(float level){if(mine==run&&heard!=null)heard.loud(level);}
            @Override public void lost(){if(mine==run&&heard!=null&&mic!=null)direct(c);}
        });
    }
    /** Our own recording does not work here, so let the recognizer make one. */
    private void direct(Context c){own=false;failures=0;release();shut();again(c,0);}
    private void trouble(String why){Heard h=heard;stop();if(h!=null)h.trouble(why);}
    void start(Context c,Heard heard){
        stop();this.heard=heard;failures=0;own=Build.VERSION.SDK_INT>=33;
        // After falling back to US English, ask again now and then: the missing model may have arrived.
        if(language==null||fell!=0&&SystemClock.elapsedRealtime()-fell>600000){language=Speech.language(LocaleList.getDefault().toLanguageTags(),PhotoContacts.country(c));fell=0;}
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
        if(once||own)release();
        if(own&&mic==null)record(c);
        if(recognizer==null){recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(c);recognizer.setRecognitionListener(new Session(c,recognizer));}
        last="";began=SystemClock.elapsedRealtime();
        Intent ask=ask();
        if(own&&Build.VERSION.SDK_INT>=33)try{
            sound=mic.connect();
            ask.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,sound)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,AudioFormat.ENCODING_PCM_16BIT)
                .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,Mic.RATE)
                .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION,RecognizerIntent.EXTRA_AUDIO_SOURCE);
        }catch(IOException noPipe){direct(c);return;}
        recognizer.startListening(ask);
    }
    private Intent ask(){
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,language)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,5)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,2500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,2500L);
    }
    private final class Session implements RecognitionListener {
        private final Context c;private final SpeechRecognizer r;
        Session(Context c,SpeechRecognizer r){this.c=c;this.r=r;}
        private void guesses(Bundle b){
            ArrayList<String> all=b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            heard.guesses(all==null||all.size()<2?new ArrayList<>():Speech.others(all));
        }
        private boolean mine(){return recognizer==r&&heard!=null;}
        /** Hand over what was heard, then carry on unless that ended the listening. */
        private void ended(String s,long delay){
            int now=run;failures=0;
            if(!s.isEmpty())heard.words(s,true);
            if(now==run&&heard!=null)again(c,delay);
        }
        @Override public void onPartialResults(Bundle b){String s=text(b);if(mine()&&!s.isEmpty()){last=s;heard.words(s,false);}}
        /** One stretch of speech is complete, and the same session goes on. */
        @Override public void onSegmentResults(Bundle b){
            if(!mine())return;
            String s=text(b);if(s.isEmpty())s=last;
            last="";failures=0;
            guesses(b);
            if(!s.isEmpty())heard.words(s,true);
        }
        @Override public void onEndOfSegmentedSession(){if(mine())ended(last,0);}
        @Override public void onResults(Bundle b){if(mine()){guesses(b);String s=text(b);ended(s.isEmpty()?last:s,0);}}
        @Override public void onError(int code){
            if(!mine())return;
            lastError=code;
            if(code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){
                // Silence, or it gave up on the ending. Words heard before that still count.
                boolean quick=last.isEmpty()&&SystemClock.elapsedRealtime()-began<400;
                if(!quick){ended(last,0);return;}
                if(++failures<(own?4:8)){again(c,300);return;}
                if(own){direct(c);return;}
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
            if(own&&code!=SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS&&code!=12&&code!=13){
                String s=last;last="";
                if(!s.isEmpty()){int now=run;heard.words(s,true);if(now!=run||heard==null)return;}
                direct(c);return;
            }
            String why;
            switch(code){
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:why="Microphone access is off. Open Space Dive to turn it on.";break;
                case SpeechRecognizer.ERROR_AUDIO:why="Another app is using the microphone.";break;
                case 12:case 13: // Language not supported, or its model is not on the phone yet.
                    if(Build.VERSION.SDK_INT>=33)try{r.triggerModelDownload(ask());}catch(RuntimeException ignored){}
                    // Regional English models are often missing where US English is present.
                    if(language.startsWith("en")&&!language.equals("en-US")){language="en-US";fell=Math.max(1,SystemClock.elapsedRealtime());release();again(c,0);return;}
                    why=Build.VERSION.SDK_INT>=33?"Android is getting the speech model for your language. Try again in a minute."
                        :"The speech model for your language is missing. Add it in your phone’s settings for offline speech recognition.";break;
                default:why="Speech recognition stopped (code "+code+").";
            }
            trouble(why);
        }
        @Override public void onReadyForSpeech(Bundle b){if(mine())handed();}
        @Override public void onBeginningOfSpeech(){}
        /** Recognizers report about -2 for a quiet room and 10 for a voice close by. */
        @Override public void onRmsChanged(float v){if(mine()&&!own)heard.loud(Math.max(0,Math.min(1,(v-1)/8)));}
        @Override public void onBufferReceived(byte[] b){}
        @Override public void onEndOfSpeech(){}
        @Override public void onEvent(int t,Bundle b){}
    }
    private static String text(Bundle b){
        ArrayList<String> all=b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return all==null||all.isEmpty()||all.get(0)==null?"":all.get(0).trim();
    }
}
