package kr.showerhelper.app;

import android.Manifest;
import android.app.*;
import android.bluetooth.BluetoothManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class SetupActivity extends Activity {
 private final Handler handler=new Handler(Looper.getMainLooper());
 private CheckBox accessStatus, permissionStatus, bluetoothStatus, locationStatus, notificationStatus;
 private TextView beaconStatus, backupStatus;
 private int dp(int n){return AppChrome.dp(this,n);}
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);
  LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(24),0,dp(24),dp(24));scroll.addView(content);

  LinearLayout permissions=card(content);
  accessStatus=permissionRow(permissions,"App blocking",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));divider(permissions);
  permissionStatus=permissionRow(permissions,"Nearby devices",this::appSettings);divider(permissions);
  bluetoothStatus=permissionRow(permissions,"Bluetooth",()->startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));divider(permissions);
  locationStatus=permissionRow(permissions,"Location",()->{
   if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)appSettings();
   else startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
  });divider(permissions);
  notificationStatus=permissionRow(permissions,"Notifications",()->startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
  beaconStatus=settingRow(card(content),"Home beacon",null);
  beaconStatus.setTextSize(14);
  LinearLayout more = card(content);
  settingRow(more,"Lock Rules",()->startActivity(new Intent(this,RulesActivity.class)));
  divider(more);
  backupStatus=settingRow(more,"Stats backup",()->new AlertDialog.Builder(this)
    .setTitle("Stats backup").setMessage("Stats are saved automatically to Downloads/ShowerHelper. After reinstalling, select the latest backup file to restore them.")
    .setPositiveButton("Restore",(d,w)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
      .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json"),41))
    .setNeutralButton("Back up now",(d,w)->HistoryBackup.schedule(this)).setNegativeButton("Close",null).show());
  AppChrome.install(this, scroll, "Settings");
 }
 private LinearLayout card(LinearLayout parent){
  LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setBackground(AppChrome.surface(this,0xffffffff,16));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(24);parent.addView(card,lp);return card;
 }
 private void divider(LinearLayout parent){
  View line=new View(this);line.setBackgroundColor(0xffeff0f2);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.setMargins(dp(18),0,dp(18),0);parent.addView(line,lp);
 }
 private CheckBox permissionRow(LinearLayout parent, String title, Runnable openSettings) {
  CheckBox row = new CheckBox(this) {
   // Android owns the state. Only refresh it after reading the system settings.
   @Override public void toggle() {}
   @Override public CharSequence getAccessibilityClassName() { return Switch.class.getName(); }
  };
  row.setButtonDrawable(null);
  row.setBackground(null);
  row.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.permission_switch, 0);
  row.setCompoundDrawablePadding(dp(12));
  row.setPadding(dp(18), dp(12), dp(18), dp(12));
  row.setMinHeight(dp(60));
  row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
  row.setText(title);
  row.setTextSize(16);
  row.setTextColor(Face.INK);
  row.setTypeface(Typeface.DEFAULT);
  row.setOnClickListener(v -> openSettings.run());
  parent.addView(row, -1, -2);
  return row;
 }

 private TextView settingRow(LinearLayout parent,String title,Runnable action){
  LinearLayout row=new LinearLayout(this);row.setBaselineAligned(false);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(18),dp(17),dp(18),dp(17));row.setMinimumHeight(dp(action == null ? 64 : 60));
  TextView label=AppChrome.text(this,title,16,Face.INK);label.setIncludeFontPadding(false);label.setGravity(Gravity.CENTER_VERTICAL);row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
  TextView value=AppChrome.text(this,"",13,Face.MUTED);value.setIncludeFontPadding(false);value.setGravity(Gravity.CENTER_VERTICAL);row.addView(value);
  if(action!=null){
   ImageView arrow=new ImageView(this);arrow.setImageResource(R.drawable.chevron_right);
   arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   LinearLayout.LayoutParams arrowLayout=new LinearLayout.LayoutParams(dp(18),dp(18));arrowLayout.leftMargin=dp(12);row.addView(arrow,arrowLayout);
   row.setFocusable(true);row.setOnClickListener(v->action.run());
  }
  parent.addView(row);return value;
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==41 && result==RESULT_OK && data!=null && data.getData()!=null)HistoryBackup.restore(this,data.getData());
 }
 private void appSettings(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));}
 private void render() {
  backupStatus.setText(HistoryBackup.status(this));
  String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
  ComponentName component = new ComponentName(this, ShowerAccessibilityService.class);
  boolean access = LockState.ready(this);
  if (!access && enabled != null) {
   for (String name : enabled.split(":")) {
    if (component.equals(ComponentName.unflattenFromString(name))) access = true;
   }
  }
  accessStatus.setChecked(access);
  boolean connect = checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
  boolean nearby = connect && checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
  permissionStatus.setChecked(nearby);
  android.bluetooth.BluetoothAdapter adapter = getSystemService(BluetoothManager.class).getAdapter();
  boolean bluetooth = connect && adapter != null && adapter.isEnabled();
  bluetoothStatus.setChecked(bluetooth);
  locationStatus.setChecked(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    && getSystemService(android.location.LocationManager.class).isLocationEnabled());
  notificationStatus.setChecked(getSystemService(NotificationManager.class).areNotificationsEnabled());
  BeaconService.ensureStarted(this);
  String reception = BeaconService.receptionStatus();
  if (!nearby) reception = "Allow nearby devices";
  else if (!bluetooth) reception = "Bluetooth off";
  beaconStatus.setText(reception);
  beaconStatus.setTextColor(reception.startsWith("Receiving") ? getColor(R.color.accent) : Face.MUTED);
 }
 private final Runnable refresh=new Runnable(){public void run(){
  if(LockState.ready(SetupActivity.this)&&(LockState.locked(SetupActivity.this)||LockState.prefs(SetupActivity.this).contains("pending"))){LockState.open(SetupActivity.this);return;}
  render();handler.postDelayed(this,1000);
 }};
 @Override public void onResume(){super.onResume();refresh.run();}
 @Override public void onPause(){handler.removeCallbacks(refresh);super.onPause();}
 @Override public void onBackPressed(){startActivity(new Intent(this,Face.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));finish();}
}
