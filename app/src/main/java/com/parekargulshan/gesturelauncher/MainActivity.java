package com.parekargulshan.gesturelauncher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.activity.ComponentActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.framework.image.MediaImageBuilder;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends ComponentActivity {
    private static final int CAMERA_PERMISSION = 41;
    private final String[] gestureNames = {"Fist (0)", "1 finger", "2 fingers", "3 fingers", "4 fingers", "5 fingers"};
    private final Map<Integer,String> mappings = new LinkedHashMap<>();
    private final Map<Integer,String> appLabels = new HashMap<>();
    private final String PREF = "gesture_settings";
    private LinearLayout root;
    private PreviewView preview;
    private TextView status;
    private HandLandmarker landmarker;
    private ExecutorService cameraExecutor;
    private long lastTrigger = 0, stableSince = 0;
    private int candidate = -1;
    private boolean triggered = false, cameraStarted = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(15,23,42));
        getWindow().setNavigationBarColor(Color.rgb(15,23,42));
        loadMappings();
        cameraExecutor = Executors.newSingleThreadExecutor();
        buildUi();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera();
        else ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
    }

    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(18,14,18,14); root.setBackgroundColor(Color.rgb(15,23,42));
        TextView title = text("Gesture Launcher",25,true); root.addView(title);
        TextView help = text("Show your hand to the front camera. Assign each finger count to an installed app.",14,false);
        help.setTextColor(Color.LTGRAY); root.addView(help);
        preview = new PreviewView(this); preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        LinearLayout.LayoutParams cameraParams = new LinearLayout.LayoutParams(-1,0,1);
        cameraParams.setMargins(0,12,0,10); root.addView(preview,cameraParams);
        status = text("Starting camera…",16,true); status.setGravity(Gravity.CENTER); root.addView(status);
        Button manage = button("Configure gesture → app mappings"); manage.setOnClickListener(v -> manageMappings()); root.addView(manage);
        Button stop = button("Pause camera detection"); stop.setOnClickListener(v -> { stopCamera(); status.setText("Detection paused. Reopen the app or restart camera."); }); root.addView(stop);
        TextView saved = text("Saved mappings appear below. Detection works only while this screen is open.",12,false);
        saved.setTextColor(Color.LTGRAY); root.addView(saved);
        setContentView(root);
        refreshMappingSummary();
    }

    private TextView text(String value,int size,boolean bold) {
        TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(Color.WHITE);
        if(bold)t.setTypeface(null,1); t.setPadding(0,7,0,7); return t;
    }
    private Button button(String value) { Button b=new Button(this); b.setText(value); b.setAllCaps(false); return b; }

    private void manageMappings() {
        ArrayList<AppInfo> apps = getApps();
        if(apps.isEmpty()){ Toast.makeText(this,"No launchable apps found.",Toast.LENGTH_SHORT).show(); return; }
        String[] names = new String[apps.size()];
        for(int i=0;i<apps.size();i++) names[i]=apps.get(i).label;
        String[] choices = new String[gestureNames.length];
        for(int i=0;i<choices.length;i++) {
            String mapped=appLabels.get(i);
            choices[i]=gestureNames[i]+"  →  "+(mapped==null?"Not assigned":mapped);
        }
        new AlertDialog.Builder(this).setTitle("Choose a gesture to configure").setItems(choices,(d,which)->{
            new AlertDialog.Builder(this).setTitle("Select app for "+gestureNames[which])
                .setItems(names,(dd,index)->{
                    mappings.put(which,apps.get(index).pkg);
                    appLabels.put(which,apps.get(index).label);
                    saveMappings(); refreshMappingSummary();
                    Toast.makeText(this,gestureNames[which]+" mapped to "+apps.get(index).label,Toast.LENGTH_SHORT).show();
                }).setNegativeButton("Cancel",null).show();
        }).setNeutralButton("Clear all mappings",(d,w)->{
            mappings.clear(); appLabels.clear(); saveMappings(); refreshMappingSummary();
        }).setNegativeButton("Close",null).show();
    }

    private void refreshMappingSummary() {
        if(root==null)return;
        StringBuilder s=new StringBuilder("Mappings: ");
        if(mappings.isEmpty()) s.append("none configured");
        else for(int i=0;i<6;i++) if(mappings.containsKey(i)) s.append("\n").append(gestureNames[i]).append(" → ").append(appLabels.get(i)==null?mappings.get(i):appLabels.get(i));
        // The status area is reserved for live recognition; the summary remains in the screen subtitle.
        status.setText(mappings.isEmpty()?"Camera ready — configure a gesture below":"Camera ready — "+mappings.size()+" gesture(s) configured");
    }

    private static class AppInfo { String label,pkg; AppInfo(String l,String p){label=l;pkg=p;} }
    private ArrayList<AppInfo> getApps() {
        ArrayList<AppInfo> out=new ArrayList<>();
        Intent query=new Intent(Intent.ACTION_MAIN); query.addCategory(Intent.CATEGORY_LAUNCHER);
        for(android.content.pm.ResolveInfo r:getPackageManager().queryIntentActivities(query,0)) {
            String pkg=r.activityInfo.packageName;
            if(!pkg.equals(getPackageName())) out.add(new AppInfo(r.loadLabel(getPackageManager()).toString(),pkg));
        }
        Collections.sort(out,(a,b)->a.label.compareToIgnoreCase(b.label)); return out;
    }

    private void loadMappings() {
        try {
            JSONObject data=new JSONObject(getSharedPreferences(PREF,0).getString("map","{}"));
            Iterator<String> keys=data.keys();
            while(keys.hasNext()) {
                String k=keys.next(); int id=Integer.parseInt(k); String pkg=data.getString(k);
                mappings.put(id,pkg);
                try { android.content.pm.ApplicationInfo ai=getPackageManager().getApplicationInfo(pkg,0); appLabels.put(id,getPackageManager().getApplicationLabel(ai).toString()); }
                catch(Exception ignored) { appLabels.put(id,pkg); }
            }
        } catch(Exception ignored) {}
    }
    private void saveMappings() {
        try { JSONObject data=new JSONObject(); for(Integer k:mappings.keySet())data.put(String.valueOf(k),mappings.get(k)); getSharedPreferences(PREF,0).edit().putString("map",data.toString()).apply(); }
        catch(Exception ignored) {}
    }

    private void startCamera() {
        if(cameraStarted || isFinishing())return;
        try {
            BaseOptions base=BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build();
            HandLandmarker.HandLandmarkerOptions options=HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(base).setRunningMode(RunningMode.VIDEO).setNumHands(1).build();
            landmarker=HandLandmarker.createFromOptions(this,options);
        } catch(Exception e) {
            status.setText("Hand model could not start: "+e.getMessage()); return;
        }
        ListenableFuture<ProcessCameraProvider> future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{
            try {
                ProcessCameraProvider provider=future.get();
                Preview cameraPreview=new Preview.Builder().build(); cameraPreview.setSurfaceProvider(preview.getSurfaceProvider());
                ImageAnalysis analysis=new ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                analysis.setAnalyzer(cameraExecutor,this::analyzeFrame);
                provider.unbindAll();
                provider.bindToLifecycle(this,CameraSelector.DEFAULT_FRONT_CAMERA,cameraPreview,analysis);
                cameraStarted=true; status.setText("Camera active — show 0 to 5 fingers");
            } catch(Exception e) { status.setText("Camera error: "+e.getMessage()); }
        },ContextCompat.getMainExecutor(this));
    }

    private void analyzeFrame(ImageProxy proxy) {
        try {
            if(landmarker==null || proxy.getImage()==null)return;
            MPImage image=new MediaImageBuilder(proxy.getImage()).build();
            ImageProcessingOptions processing=ImageProcessingOptions.builder()
                .setRotationDegrees(proxy.getImageInfo().getRotationDegrees()).build();
            HandLandmarkerResult result=landmarker.detectForVideo(image,processing,SystemClock.uptimeMillis());
            if(result.landmarks().isEmpty()) { runOnUiThread(()->{candidate=-1;stableSince=0;triggered=false;status.setText("Show one hand to the camera");}); return; }
            List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark> p=result.landmarks().get(0);
            int count=countFingers(p);
            long now=SystemClock.uptimeMillis();
            runOnUiThread(()->{
                status.setText("Detected: "+gestureNames[count]);
                if(candidate!=count){candidate=count;stableSince=now;triggered=false;}
                if(!triggered && now-stableSince>900 && now-lastTrigger>2500) {
                    String pkg=mappings.get(count);
                    if(pkg!=null) {
                        triggered=true; lastTrigger=now;
                        Intent launch=getPackageManager().getLaunchIntentForPackage(pkg);
                        if(launch!=null){launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(launch);}
                        else Toast.makeText(this,"Selected app is no longer installed.",Toast.LENGTH_SHORT).show();
                    }
                }
            });
        } catch(Exception ignored) { }
        finally { proxy.close(); }
    }

    private int countFingers(List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark> p) {
        int count=0;
        // In the front-camera preview, raised fingertips are above their PIP joints.
        int[] tips={8,12,16,20}, pips={6,10,14,18};
        for(int i=0;i<4;i++) if(p.get(tips[i]).y()<p.get(pips[i]).y()-0.025f)count++;
        // Thumb is extended when its tip is sufficiently far from the thumb IP joint.
        float thumbDx=Math.abs(p.get(4).x()-p.get(3).x());
        if(thumbDx>0.055f)count++;
        return Math.min(5,count);
    }

    private void stopCamera() {
        try { ProcessCameraProvider.getInstance(this).get().unbindAll(); } catch(Exception ignored) {}
        cameraStarted=false;
        if(landmarker!=null){landmarker.close();landmarker=null;}
    }
    @Override protected void onResume(){super.onResume(); if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED && !cameraStarted && landmarker==null) startCamera();}
    @Override protected void onPause(){stopCamera();super.onPause();}
    @Override protected void onDestroy(){stopCamera();if(cameraExecutor!=null)cameraExecutor.shutdown();super.onDestroy();}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==CAMERA_PERMISSION && results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED)startCamera();
        else status.setText("Camera permission is required for hand detection.");
    }
}
