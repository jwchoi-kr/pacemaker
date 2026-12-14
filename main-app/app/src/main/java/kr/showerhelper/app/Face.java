package kr.showerhelper.app;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.media.AudioManager;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public class Face extends Activity {
    static final int PAPER=0xfff8f8f7, INK=0xff212226, MUTED=0xff62636a;
    TextView readout, fraction;
    Button toggle,reset;
    Dial dial;
    FrameLayout panel;
    Handler ui=new Handler(Looper.getMainLooper());
    static String format(long ms){
        long sec=ms/1000;
        return sec>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",sec/3600,sec/60%60,sec%60):
            String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);
    }
    int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    TextView label(int size,int color){
        TextView v=new TextView(this); v.setTextColor(color);v.setTextSize(size);v.setGravity(Gravity.CENTER);return v;
    }
    Button button(int fill,int color){
        Button v=new Button(this); GradientDrawable bg=new GradientDrawable();bg.setColor(fill);bg.setCornerRadius(dp(10));
        v.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x22777777),bg,null));
        v.setAllCaps(false);v.setTextColor(color);v.setTextSize(18);v.setStateListAnimator(null);return v;
    }
    void action(String action){
        Intent i=new Intent(this,Watch.class).setAction(action);
        if(Watch.RUN.equals(action)) startForegroundService(i);else startService(i);
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);LockState.reconcileBoot(this);setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(PAPER);getWindow().setNavigationBarColor(PAPER);
        getWindow().getDecorView().setSystemUiVisibility(8192|16);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(24),0,dp(24),dp(22));root.setBackgroundColor(PAPER);AppChrome.install(this, root, "Timer");
        panel=new FrameLayout(this);root.addView(panel,new LinearLayout.LayoutParams(-1,0,1));
        dial=new Dial();panel.addView(dial);
        LinearLayout center=new LinearLayout(this);center.setGravity(Gravity.CENTER);center.setOrientation(LinearLayout.VERTICAL);panel.addView(center);
        readout = label(70, INK);
        readout.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        readout.setFontFeatureSettings("tnum");
        readout.setMaxLines(1);
        readout.setIncludeFontPadding(false);
        readout.setAutoSizeTextTypeUniformWithConfiguration(12, 70, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        center.addView(readout);
        panel.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int diameter = Math.min(dp(360), Math.min(right - left, bottom - top) - dp(18));
            int inset = Math.max(0, (right - left - diameter + dp(54)) / 2);
            center.setPadding(inset, 0, inset, 0);
        });
        fraction=label(18,MUTED);fraction.setTypeface(Typeface.MONOSPACE);center.addView(fraction);
        LinearLayout row=new LinearLayout(this);root.addView(row);
        toggle=button(getColor(R.color.accent),-1);row.addView(toggle,new LinearLayout.LayoutParams(0,dp(56),1));
        reset=button(0xffe6e6e8,INK);reset.setText("Reset");
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(100),dp(56));rp.leftMargin=dp(10);row.addView(reset,rp);
        reset.setOnClickListener(v->action(Watch.RESET));
        toggle.setOnClickListener(v->{
            if(Watch.running(this)){action(Watch.PAUSE);return;}
            action(Watch.RUN);
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},3);
        });
    }
    final Runnable refresh=new Runnable(){
        public void run(){
            if(!entered && (LockState.locked(Face.this)||LockState.prefs(Face.this).contains("pending"))) entered=LockState.enter(Face.this);
            LockState.complete(Face.this);
            BeaconService.ensureStarted(Face.this);
            if(!LockState.locked(Face.this))entered=false;
            long ms=Watch.elapsed(Face.this);boolean on=Watch.running(Face.this);
            readout.setText(format(ms)); fraction.setText(String.format(Locale.ROOT,".%02d",ms/10%100));
            toggle.setText(on?"Pause":ms==0?"Start":"Resume");reset.setVisibility(!on && ms>0?View.VISIBLE:View.GONE);
            dial.elapsed=ms;dial.invalidate();ui.postDelayed(this,on?48:100);
        }
    };
    boolean entered;
    static boolean visible;
    @Override public void onResume(){super.onResume();visible=true;entered=LockState.enter(this);if(Watch.running(this))startForegroundService(new Intent(this,Watch.class).setAction("restore"));refresh.run();}
    @Override public void onBackPressed(){if(!LockState.locked(this)||!LockState.ready(this))super.onBackPressed();}
    @Override public void onPause(){visible=false;ui.removeCallbacks(refresh);super.onPause();ShowerAccessibilityService.requestCheck();}
    class Dial extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);long elapsed;
        Dial(){super(Face.this);}
        @Override protected void onDraw(Canvas c){
            float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(dp(180),Math.min(x,y)-dp(9));
            if(r<1)return;
            c.save();c.translate(x,y);paint.setStrokeCap(Paint.Cap.ROUND);
            for(int i=0;i<60;i++){
                paint.setColor(i%5==0?MUTED:0xffbdc0c6);paint.setStrokeWidth(dp(i%5==0?2:1));
                c.drawLine(0,-r+dp(9),0,-r+dp(i%5==0?19:14),paint);c.rotate(6);
            }
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(3));paint.setColor(0xffe3e4e7);
            c.drawCircle(0,0,r,paint);paint.setColor(getColor(R.color.accent));float phase=elapsed%60000/60000f;
            c.drawArc(-r,-r,r,r,-90,360*phase,false,paint);
            c.rotate(360*phase);paint.setStyle(Paint.Style.FILL);c.drawCircle(0,-r,dp(5),paint);c.restore();
        }
    }
}
