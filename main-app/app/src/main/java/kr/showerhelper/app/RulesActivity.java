package kr.showerhelper.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.*;
import android.view.*;
import android.widget.*;

/** Read-only guide to the production arrival and timer rules. */
public class RulesActivity extends Activity {
 private final Handler handler=new Handler(Looper.getMainLooper());
 private int dp(int n){return AppChrome.dp(this,n);}
 private TextView text(String value,int size,int color){
  TextView view=AppChrome.text(this,value,size,color);view.setIncludeFontPadding(false);
  view.setLineSpacing(dp(4),1);return view;
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);
  LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
  content.setPadding(dp(24),dp(8),dp(24),dp(28));scroll.addView(content);
  page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

  page.setBackgroundColor(android.graphics.Color.WHITE);
  sectionTitle(content, "After coming home", 26);
  scheduleRow(content, "08:30 – 13:00", "Away for 20+ min", 31);
  scheduleRow(content, "18:00 – 01:00", "Away for 4+ hours", 27);
  unlockRule(content, "Unlock after 10 minutes on the timer");

  View divider = new View(this);
  divider.setBackgroundColor(0xffe8eaf0);
  LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, dp(1));
  line.topMargin = dp(39);
  content.addView(divider, line);

  sectionTitle(content, "Weekend workout", 44);
  scheduleRow(content, "08:00 – 11:00", "Locks 20 min after waking", 31);
  unlockRule(content, "Unlock after 3 minutes without a signal");
  AppChrome.install(this, page, "Lock Rules");
 }

 private void add(LinearLayout parent, View view, int top) {
  LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
  params.topMargin = dp(top);
  parent.addView(view, params);
 }

 private void sectionTitle(LinearLayout parent, String title, int top) {
  TextView heading = text(title, 18, Face.INK);
  heading.setTypeface(null, Typeface.BOLD);
  heading.setAccessibilityHeading(true);
  heading.setMinHeight(dp(26));
  heading.setGravity(Gravity.CENTER_VERTICAL);
  add(parent, heading, top);
 }

 private void scheduleRow(LinearLayout parent, String hours, String condition, int top) {
  LinearLayout row = new LinearLayout(this);
  row.setMinimumHeight(dp(26));
  row.setGravity(Gravity.CENTER_VERTICAL);
  row.setBaselineAligned(false);
  TextView range = text(hours, 20, Face.INK);
  range.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
  TextView detail = text(condition, 14, Face.MUTED);
  int available = getResources().getDisplayMetrics().widthPixels - dp(48);
  boolean stack = range.getPaint().measureText(hours) + detail.getPaint().measureText(condition)
      + dp(12) > available;
  if (stack) {
   row.setOrientation(LinearLayout.VERTICAL);
   row.addView(range);
   add(row, detail, 4);
  } else {
   row.addView(range, new LinearLayout.LayoutParams(0, -2, 1));
   row.addView(detail);
  }
  add(parent, row, top);
 }

 private void unlockRule(LinearLayout parent, String rule) {
  TextView label = text(rule, 15, getColor(R.color.accent));
  label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
  label.setMinHeight(dp(26));
  label.setGravity(Gravity.CENTER_VERTICAL);
  add(parent, label, 34);
 }

 private final Runnable refresh=new Runnable(){public void run(){
  if(LockState.ready(RulesActivity.this)&&(LockState.locked(RulesActivity.this)||LockState.prefs(RulesActivity.this).contains("pending"))){LockState.open(RulesActivity.this);return;}
  BeaconService.ensureStarted(RulesActivity.this);handler.postDelayed(this,1000);
 }};
 @Override public void onResume(){super.onResume();refresh.run();}
 @Override public void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
