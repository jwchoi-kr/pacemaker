package kr.showerhelper.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Shared shell for the timer and settings; does not own timer/service state. */
final class AppChrome {
 static int dp(Activity a,int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
 static TextView text(Activity a,String value,int size,int color){
  TextView t=new TextView(a);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;
 }
 static GradientDrawable surface(Activity a,int color,int radius){
  GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(a,radius));return d;
 }
 private static View header(Activity activity, String title) {
  boolean showBack = activity instanceof RulesActivity;
  LinearLayout bar = new LinearLayout(activity);
  bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.setBaselineAligned(false);
  bar.setPaddingRelative(dp(activity, showBack ? 12 : 24), dp(activity, 8),
      dp(activity, 24), dp(activity, 8));
  bar.setMinimumHeight(dp(activity, 64));
  if (showBack) {
   ImageButton back = new ImageButton(activity);
   back.setImageResource(R.drawable.chevron_right);
   back.setRotation(180);
   back.setBackgroundColor(Color.TRANSPARENT);
   back.setContentDescription("Back to Settings");
   back.setOnClickListener(v -> activity.finish());
   bar.addView(back, dp(activity, 48), dp(activity, 48));
  }
  TextView heading = text(activity, title, 23, Face.INK);
  heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
  heading.setIncludeFontPadding(false);
  heading.setAccessibilityHeading(true);
  bar.addView(heading);
  return bar;
 }

 static void install(Activity a, View content, String title) {
  boolean settings = a instanceof SetupActivity || a instanceof RulesActivity;
  a.getWindow().setStatusBarColor(Face.PAPER);a.getWindow().setNavigationBarColor(Face.PAPER);
  a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  LinearLayout shell=new LinearLayout(a);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackgroundColor(Face.PAPER);
  shell.addView(header(a, title), -1, -2);
  shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));
  View line=new View(a);line.setBackgroundColor(0xffe5e6e9);shell.addView(line,new LinearLayout.LayoutParams(-1,dp(a,1)));
  LinearLayout nav=new LinearLayout(a);nav.setPadding(dp(a,24),dp(a,6),dp(a,24),dp(a,6));
  nav.setBaselineAligned(false);
  addTab(a,nav,"Timer",Face.class,a instanceof Face);
  addTab(a,nav,"Stats",StatsActivity.class,a instanceof StatsActivity);
  addTab(a,nav,"Settings",SetupActivity.class,settings);
  shell.addView(nav,new LinearLayout.LayoutParams(-1,dp(a,72)));
  a.setContentView(shell);
 }
 private static void addTab(Activity a,LinearLayout nav,String name,Class<? extends Activity> target,boolean selected){
  LinearLayout tab=new LinearLayout(a);tab.setOrientation(LinearLayout.VERTICAL);tab.setGravity(Gravity.CENTER);
  tab.setBackground(surface(a,selected?0xffe9eefb:Face.PAPER,14));
  int color=selected?a.getColor(R.color.accent):Face.MUTED;
  tab.addView(new TabIcon(a,target,color),new LinearLayout.LayoutParams(dp(a,24),dp(a,24)));
  TextView label=text(a,name,12,color);label.setGravity(Gravity.CENTER);label.setPadding(0,dp(a,3),0,0);
  if(selected)label.setTypeface(null,Typeface.BOLD);
  tab.addView(label);tab.setContentDescription(name);tab.setSelected(selected);tab.setFocusable(true);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(dp(a,5),0,dp(a,5),0);nav.addView(tab,lp);
  tab.setOnClickListener(v->{
   if(selected){if(target==SetupActivity.class && a instanceof RulesActivity)a.finish();return;}
   if(target!=Face.class&&LockState.ready(a)&&(LockState.locked(a)||LockState.prefs(a).contains("pending"))){
    Toast.makeText(a,"Finish the timer to switch tabs.",Toast.LENGTH_SHORT).show();return;
   }
   a.startActivity(new Intent(a,target)
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
   a.overridePendingTransition(0,0);
   if(!(a instanceof Face))a.finish();
  });
 }
 private static final class TabIcon extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Class<?> target;
  TabIcon(Activity a,Class<?> target,int color){super(a);this.target=target;p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(Canvas c){
   c.save();c.scale(getWidth()/24f,getHeight()/24f);
   if(target==StatsActivity.class){
    c.drawLine(5,20,5,14,p);c.drawLine(12,20,12,5,p);c.drawLine(19,20,19,10,p);
   }else if(target==SetupActivity.class){
    c.drawCircle(12,12,7,p);c.drawCircle(12,12,2.5f,p);
    for(int i=0;i<8;i++){c.drawLine(12,2,12,4,p);c.rotate(45,12,12);}
   }else{
    c.drawCircle(12,13,8,p);c.drawLine(12,13,12,8,p);c.drawLine(9,2,15,2,p);c.drawLine(12,2,12,5,p);
   }
   c.restore();
  }
 }
}
