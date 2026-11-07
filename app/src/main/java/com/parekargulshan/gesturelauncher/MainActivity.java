package com.parekargulshan.gesturelauncher;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    LinearLayout root;
    final Map<String,String> mappings = new LinkedHashMap<>();
    final String PREF = "gesture_map";

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(17,24,39));
        getWindow().setNavigationBarColor(Color.rgb(17,24,39));
        loadMappings();
        buildUi();
        if (getIntent().getBooleanExtra("open_pad", false)) showPad();
    }

    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); if (intent.getBooleanExtra("open_pad", false)) showPad(); }

    void buildUi() {
        root = new LinearLayout(this); root.setOrientation(1); root.setPadding(22,24,22,18);
        root.setBackgroundColor(Color.rgb(17,24,39));
        TextView title = label("Gesture Launcher",27,true); root.addView(title);
        TextView sub = label("Draw a letter. Choose the app you want to open.",15,false);
        sub.setTextColor(Color.LTGRAY); root.addView(sub);
        Button draw = button("Open drawing pad"); draw.setOnClickListener(v -> showPad()); root.addView(draw);
        Button overlay = button("Enable / disable floating button");
        overlay.setOnClickListener(v -> toggleOverlay()); root.addView(overlay);
        Button manage = button("Manage gesture mappings");
        manage.setOnClickListener(v -> manageMappings()); root.addView(manage);
        TextView info = label("\nHow to use\n1. Enable the floating button.\n2. Tap the bubble from any screen.\n3. Draw a letter in the pad.\n4. Select the matching app.\n\nWorks offline. Android requires 'Display over other apps' permission for the floating button.",15,false);
        info.setTextColor(Color.rgb(209,213,219)); root.addView(info);
        setContentView(root);
    }

    TextView label(String s,int size,boolean bold){ TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE); if(bold)t.setTypeface(null,1); t.setPadding(0,9,0,9); return t; }
    Button button(String s){ Button b=new Button(this); b.setText(s); b.setAllCaps(false); return b; }

    void showPad() {
        LinearLayout box = new LinearLayout(this); box.setOrientation(1); box.setPadding(18,18,18,18); box.setBackgroundColor(Color.rgb(31,41,55));
        box.addView(label("Draw one letter",22,true));
        GesturePad pad = new GesturePad(this); LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,0,1); pp.setMargins(0,10,0,10); box.addView(pad,pp);
        box.addView(label("Draw slowly and use most of the pad area.",13,false));
        LinearLayout row=new LinearLayout(this);
        Button clear=button("Clear"); clear.setOnClickListener(v->pad.clear()); row.addView(clear,new LinearLayout.LayoutParams(0,-2,1));
        Button match=button("Find apps"); row.addView(match,new LinearLayout.LayoutParams(0,-2,1));
        box.addView(row);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(box).setNegativeButton("Close",null).create();
        match.setOnClickListener(v->findMatches(pad));
        dialog.show();
    }

    void findMatches(GesturePad pad) {
        char letter=pad.guess();
        if(letter=='?'){ Toast.makeText(this,"Please draw a clearer letter.",Toast.LENGTH_SHORT).show(); return; }
        ArrayList<AppInfo> all=getApps(), matches=new ArrayList<>();
        String wanted=mappings.get(String.valueOf(letter));
        for(AppInfo a:all) if(wanted!=null && !wanted.isEmpty() && a.pkg.equals(wanted)) matches.add(a);
        for(AppInfo a:all) if(a.label.toLowerCase(Locale.ROOT).startsWith(String.valueOf(letter).toLowerCase(Locale.ROOT)) && !matches.contains(a)) matches.add(a);
        if(matches.isEmpty()) for(AppInfo a:all) if(a.label.toLowerCase(Locale.ROOT).contains(String.valueOf(letter).toLowerCase(Locale.ROOT))) matches.add(a);
        if(matches.isEmpty()){ Toast.makeText(this,"No installed app matched '"+letter+"'. Add a mapping.",Toast.LENGTH_LONG).show(); return; }
        String[] names=new String[matches.size()]; for(int i=0;i<names.length;i++) names[i]=matches.get(i).label;
        new AlertDialog.Builder(this).setTitle("Gesture '"+letter+"' — choose an app").setItems(names,(d,w)->launch(matches.get(w).pkg)).setNegativeButton("Cancel",null).show();
    }

    static class AppInfo { String label,pkg; AppInfo(String l,String p){label=l;pkg=p;} }
    ArrayList<AppInfo> getApps(){
        ArrayList<AppInfo> list=new ArrayList<>();
        Intent i=new Intent(Intent.ACTION_MAIN); i.addCategory(Intent.CATEGORY_LAUNCHER);
        for(android.content.pm.ResolveInfo ri:getPackageManager().queryIntentActivities(i,0)){
            String pkg=ri.activityInfo.packageName;
            if(!pkg.equals(getPackageName())) list.add(new AppInfo(ri.loadLabel(getPackageManager()).toString(),pkg));
        }
        Collections.sort(list,(a,b)->a.label.compareToIgnoreCase(b.label)); return list;
    }
    void launch(String pkg){ Intent i=getPackageManager().getLaunchIntentForPackage(pkg); if(i!=null)startActivity(i); }

    void manageMappings(){
        ArrayList<AppInfo> apps=getApps(); String[] labels=new String[apps.size()]; for(int i=0;i<apps.size();i++)labels[i]=apps.get(i).label;
        EditText letter=new EditText(this); letter.setHint("One letter (A-Z)"); letter.setSingleLine();
        letter.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(1)});
        new AlertDialog.Builder(this).setTitle("Add / change mapping").setMessage("Enter a letter, then choose an installed app.")
            .setView(letter).setPositiveButton("Choose app",(d,w)->{
                String key=letter.getText().toString().trim().toUpperCase(Locale.ROOT);
                if(key.isEmpty())return;
                new AlertDialog.Builder(this).setTitle("Map "+key+" to").setItems(labels,(dd,which)->{
                    mappings.put(key,apps.get(which).pkg); saveMappings(); Toast.makeText(this,"Mapping saved",Toast.LENGTH_SHORT).show();
                }).show();
            }).setNeutralButton("View mappings",(d,w)->{
                StringBuilder s=new StringBuilder(); for(String k:mappings.keySet())s.append(k).append(" → ").append(mappings.get(k)).append("\n");
                new AlertDialog.Builder(this).setTitle("Saved mappings").setMessage(s.length()==0?"No custom mappings yet.":s.toString()).setPositiveButton("OK",null).show();
            }).setNegativeButton("Cancel",null).show();
    }
    void loadMappings(){
        try { String raw=getSharedPreferences(PREF,0).getString("data","{}"); JSONObject o=new JSONObject(raw); Iterator<String> it=o.keys(); while(it.hasNext()){String k=it.next();mappings.put(k,o.getString(k));} } catch(Exception ignored){}
    }
    void saveMappings(){ try { getSharedPreferences(PREF,0).edit().putString("data",new JSONObject(mappings).toString()).apply(); } catch(Exception ignored){} }
    void toggleOverlay(){
        if(!Settings.canDrawOverlays(this)){ Intent i=new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:"+getPackageName())); startActivity(i); Toast.makeText(this,"Allow Display over other apps, then return and tap again.",Toast.LENGTH_LONG).show(); return; }
        Intent i=new Intent(this,FloatingButtonService.class);
        if(FloatingButtonService.running) stopService(i); else startService(i);
        Toast.makeText(this,FloatingButtonService.running?"Floating button stopped":"Floating button started",Toast.LENGTH_SHORT).show();
    }
}
