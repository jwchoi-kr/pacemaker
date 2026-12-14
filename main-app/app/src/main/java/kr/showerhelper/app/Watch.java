package kr.showerhelper.app;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import java.io.*;

public class Watch extends Service {
    static final String RUN="run", PAUSE="pause", RESET="reset";
    static final int ID=7;
    final Handler handler=new Handler(Looper.getMainLooper());
    PowerManager.WakeLock awake;
    AudioTrack voice;
    SharedPreferences state;
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("watch", MODE_PRIVATE); }
    static boolean running(Context c) {
        SharedPreferences p=prefs(c);
        return p.getBoolean("on",false) && p.getInt("boot",-1)==Settings.Global.getInt(c.getContentResolver(),"boot_count",0);
    }
    static long elapsed(Context c) {
        SharedPreferences p=prefs(c);
        return TimerPolicy.elapsed(p.getLong("saved",0),p.getLong("start",0),running(c),SystemClock.elapsedRealtime());
    }
    @Override public void onCreate(){
        super.onCreate();
        state=prefs(this);
        awake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Minute:running");
        NotificationChannel channel=new NotificationChannel("watch",getString(R.string.app_name),NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        String action=intent==null?"":intent.getAction();
        LockState.reconcileBoot(this);
        if(intent==null && LockState.locked(this))LockState.open(this);
        long now=elapsed(this);
        if(RUN.equals(action) && !running(this))
            state.edit().putBoolean("on",true).putLong("start",SystemClock.elapsedRealtime())
                .putInt("boot",Settings.Global.getInt(getContentResolver(),"boot_count",0)).commit();
        if(PAUSE.equals(action)||RESET.equals(action)){
            state.edit().putBoolean("on",false).putLong("saved",RESET.equals(action)?0:now).commit();
            spoken=now/60000;
            LockState.complete(this);
            handler.removeCallbacksAndMessages(null);
            stopVoice();
            if(awake.isHeld()) awake.release();
        }
        if(RESET.equals(action)){
            stopForeground(STOP_FOREGROUND_REMOVE);
            getSystemService(NotificationManager.class).cancel(ID);
            stopSelf();
            return START_NOT_STICKY;
        }
        boolean on=running(this);
        spoken=elapsed(this)/60000;
        android.widget.RemoteViews card = new android.widget.RemoteViews(getPackageName(), R.layout.stopwatch_notification);
        long measured = elapsed(this);
        card.setDisplayedChild(R.id.time_slot, on ? 0 : 1);
        card.setChronometer(R.id.live_time, SystemClock.elapsedRealtime() - measured, null, on);
        card.setTextViewText(R.id.frozen_time, Face.format(measured));
        String control = on ? "Pause" : "Resume";
        card.setTextViewText(R.id.transport, control);
        Intent command = new Intent(this, Watch.class).setAction(on ? PAUSE : RUN);
        card.setOnClickPendingIntent(R.id.transport, PendingIntent.getService(this, on ? 1 : 2, command, PendingIntent.FLAG_IMMUTABLE));
        Notification.Builder b = new Notification.Builder(this, "watch")
            .setSmallIcon(R.drawable.watch).setColor(getColor(R.color.accent))
            .setContentTitle(getString(R.string.app_name)).setSubText(on ? "Running" : "Paused")
            .setOnlyAlertOnce(true).setShowWhen(false).setOngoing(on)
            .setStyle(new Notification.DecoratedCustomViewStyle())
            .setCustomContentView(card).setCustomBigContentView(card)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Face.class), PendingIntent.FLAG_IMMUTABLE));
        if(on){
            startForeground(ID,b.build());
            if(!awake.isHeld()) awake.acquire();
            handler.removeCallbacks(tick);
            schedule();
        }else{
            getSystemService(NotificationManager.class).notify(ID,b.build());
            stopForeground(STOP_FOREGROUND_DETACH); stopSelf();
        }
        return on?START_STICKY:START_NOT_STICKY;
    }
    void schedule(){ handler.postDelayed(tick,Math.min(1000,60000-elapsed(this)%60000)); }
    long spoken=-1;
    final Runnable tick=new Runnable(){
        public void run(){
            long minute=elapsed(Watch.this)/60000;
            LockState.complete(Watch.this);
            if(running(Watch.this)){ if(minute>0 && minute!=spoken){speak(minute);spoken=minute;} schedule(); }
        }
    };
    void clip(ByteArrayOutputStream out,String key)throws IOException{
        try(InputStream in=getAssets().open("voice/"+key+".pcm")){
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))!=-1) out.write(buf,0,n);
        }
    }
    private void appendMinutePhrase(ByteArrayOutputStream data, long minute) throws IOException {
        if (minute < 100) {
            clip(data, "m" + minute);
            return;
        }
        String[] units = {"", "thousand", "million", "billion", "trillion"};
        long scale = 1_000_000_000_000L;
        for (int i = units.length - 1; i >= 0; i--, scale /= 1000) {
            int group = (int) (minute / scale % 1000);
            if (group == 0) continue;
            if (group >= 100) {
                clip(data, "n" + group / 100);
                clip(data, "hundred");
            }
            if (group % 100 != 0) clip(data, "n" + group % 100);
            if (i > 0) clip(data, units[i]);
        }
        clip(data, "suffix");
    }

    void speak(long minute){
        try{
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            clip(data, "time");
            // Half a second of silence at 22,050 Hz, mono, 16-bit PCM.
            data.write(new byte[22_050]);
            appendMinutePhrase(data, minute);
            byte[] bytes=data.toByteArray();
            stopVoice();
            voice=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(22050).setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bytes.length).build();
            voice.write(bytes,0,bytes.length);
            voice.play();
        }catch(Exception e){android.util.Log.e("Minute","Voice playback failed",e);}
    }
    void stopVoice(){if(voice!=null){voice.release();voice=null;}}
    @Override public void onDestroy(){
        handler.removeCallbacksAndMessages(null);stopVoice();if(awake.isHeld()) awake.release();super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
