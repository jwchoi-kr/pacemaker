package kr.showerhelper.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class StatsActivity extends Activity {
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
    private YearMonth month;
    private LocalDate selectedDate;
    private LinearLayout days;
    private ScrollView scroll;
    private TextView monthTitle;
    private Button next;
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final int LINE = 0xffe8eaed;
    private int accent() { return getColor(R.color.accent); }


    private int dp(int n) { return AppChrome.dp(this,n); }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        month = saved == null ? YearMonth.now(KOREA) : YearMonth.parse(saved.getString("month"));
        selectedDate = saved == null ? LocalDate.now(KOREA) : LocalDate.parse(saved.getString("date", LocalDate.now(KOREA).toString()));
        LinearLayout page = column();
        page.setPadding(dp(16),0,dp(16),0);
        page.setBackgroundColor(0xffffffff);
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        Button previous = monthButton("‹","Previous month");
        previous.setOnClickListener(v -> showMonth(month.minusMonths(1)));

        monthTitle = label("",20,Face.INK,true);
        monthTitle.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.addView(monthTitle,new LinearLayout.LayoutParams(0,-2,1));
        toolbar.addView(previous,dp(48),dp(48));
        next = monthButton("›","Next month");
        next.setOnClickListener(v -> showMonth(month.plusMonths(1)));
        toolbar.addView(next,dp(48),dp(48));
        page.addView(toolbar);

        scroll = new ScrollView(this);
        days = column();
        scroll.addView(days);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        AppChrome.install(this, page, "Stats");
    }

    @Override protected void onResume() {
        super.onResume();
        if (LockState.ready(this) && (LockState.locked(this) || LockState.prefs(this).contains("pending"))) {
            LockState.open(this);
            return;
        }
        BeaconService.ensureStarted(this);
        showMonth(month);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("month",month.toString());
        state.putString("date",selectedDate.toString());
    }

    private Button monthButton(String symbol,String description) {
        Button button = new Button(this, null, android.R.attr.borderlessButtonStyle);
        button.setText(symbol);
        button.setTextSize(24);
        button.setMinWidth(0);
        button.setPadding(0,0,0,0);
        button.setContentDescription(description);
        return button;
    }

    private void showMonth(YearMonth selected) {
        month = selected;
        LocalDate today = LocalDate.now(KOREA);
        boolean current = month.equals(YearMonth.from(today));
        next.setEnabled(!current);
        monthTitle.setText(MONTH.format(month));
        SharedPreferences prefs = LockState.prefs(this);
        days.removeAllViews();
        if (!YearMonth.from(selectedDate).equals(month) || selectedDate.isAfter(today)) {
            selectedDate = current ? today : month.atEndOfMonth();
        }
        LinearLayout weekdays = new LinearLayout(this);
        days.addView(weekdays);
        weekdays.addView(new View(this),dp(36),1);
        for (String weekday : new String[]{"M","T","W","T","F","S","S"}) {
            TextView name = label(weekday,12,Face.MUTED,true);
            name.setGravity(Gravity.CENTER);
            weekdays.addView(name,new LinearLayout.LayoutParams(0,dp(30),1));
        }
        int offset = month.atDay(1).getDayOfWeek().getValue()-1;
        int weeks = (offset+month.lengthOfMonth()+6)/7;
        for (int week=0; week<weeks; week++) {
            divider(days);
            LinearLayout row = new LinearLayout(this);
            row.setBaselineAligned(false);
            row.setPadding(0,dp(3),0,dp(3));
            days.addView(row);
            LinearLayout periods = column();
            row.addView(periods,dp(36),-2);
            slot(periods,"",17,Face.INK,24);
            slot(periods,"AM",12,Face.MUTED,19);
            slot(periods,"PM",12,Face.MUTED,19);
            for (int weekday=0; weekday<7; weekday++) {
                int day = week*7 + weekday-offset+1;
                LinearLayout cell = column();
                row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));
                if (day<1 || day>month.lengthOfMonth()) continue;
                LocalDate date = month.atDay(day);
                boolean active = date.equals(selectedDate);
                if (active) cell.setBackground(AppChrome.surface(this,0xffedf1fb,9));
                boolean future = date.isAfter(today);
                slot(cell,String.valueOf(day),17,active ? accent() : future ? 0xff999da4 : Face.INK,24);
                if (future) continue;
                boolean am = completed(prefs,"workout-"+date);
                boolean pm = completed(prefs,date.toString());
                completionSlot(cell, am);
                completionSlot(cell, pm);
                cell.setSelected(active);
                cell.setFocusable(true);
                cell.setContentDescription(DAY.format(date)+(am ? ", Morning completed" : "")+(pm ? ", Evening completed" : ""));
                cell.setOnClickListener(v -> {selectedDate=date; showMonth(month);});
            }
        }
        divider(days);
        TextView dateTitle = label(DAY.format(selectedDate),20,Face.INK,true);
        dateTitle.setPadding(0,dp(14),0,dp(6));
        days.addView(dateTitle);
        addMission("Morning","workout-"+selectedDate,prefs);
        addMission("Evening",selectedDate.toString(),prefs);
    }

    private boolean completed(SharedPreferences prefs,String key) {
        return "완료".equals(prefs.getString("missionState/"+key,""));
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(LINE);
        parent.addView(line,-1,dp(1));
    }

    private void slot(LinearLayout column,String text,int size,int color,int height) {
        TextView item = label(text,size,color,true);
        item.setGravity(Gravity.CENTER);
        item.setIncludeFontPadding(false);
        item.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        // The date cell announces both results. Scale the rows with system font size.
        column.addView(item, -1, slotHeight(height));
    }

    private int slotHeight(int height) {
        float scaled = android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, height, getResources().getDisplayMetrics());
        return Math.max(dp(height), (int) Math.ceil(scaled));
    }

    private void completionSlot(LinearLayout cell, boolean completed) {
        ImageView mark = new ImageView(this);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        mark.setScaleType(ImageView.ScaleType.CENTER);
        if (completed) mark.setImageResource(R.drawable.mission_check);
        cell.addView(mark, -1, slotHeight(19));
    }

    private void addMission(String period,String key,SharedPreferences prefs) {
        if (!completed(prefs,key)) return;
        long seconds = prefs.getLong("missionDuration/"+key,0)/1000;
        ZonedDateTime end = Instant.ofEpochMilli(prefs.getLong("missionEnd/"+key,0)).atZone(KOREA);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0,dp(8),0,dp(8));
        TextView icon = label(period.equals("Morning") ? "☼" : "☾",22,Face.MUTED,false);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(icon,dp(30),-2);
        row.addView(label(period,16,Face.INK,true),new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout timing = column();
        timing.setGravity(Gravity.END);
        timing.addView(label(seconds/60+"m "+seconds%60+"s",18,Face.INK,true));
        String endDay = selectedDate.equals(end.toLocalDate()) ? "" : DAY.format(end)+" ";
        timing.addView(label("Finished "+endDay+CLOCK.format(end),13,Face.MUTED,false));
        row.addView(timing);
        days.addView(row);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private TextView label(String value,int size,int color,boolean bold) {
        TextView view = AppChrome.text(this,value,size,color);
        if (bold) view.setTypeface(null,Typeface.BOLD);
        return view;
    }
}
