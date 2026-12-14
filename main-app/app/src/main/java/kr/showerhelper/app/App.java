package kr.showerhelper.app;
public class App extends android.app.Application {
 @Override public void onCreate(){super.onCreate();LockState.reconcileBoot(this);HistoryBackup.schedule(this);}
}
