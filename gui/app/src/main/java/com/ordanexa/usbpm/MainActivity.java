package com.ordanexa.usbpm;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.hardware.usb.*;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Activity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private LocalAdb adb;
    private volatile boolean ready=false,busy=false;
    private LinearLayout root,devices,apps,controls;
    private TextView status,selectedTitle;
    private EditText pairPort,pairCode,connectPort;
    private UsbManager usb;
    private UsbDevice selected;
    private String dump="";
    private final Map<String,String> manual=new HashMap<>();
    private final Map<String,JSONObject> inventory=new LinkedHashMap<>();
    private boolean destroyed=false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        usb=(UsbManager)getSystemService(USB_SERVICE);
        if(android.os.Process.myUid()/100000!=0) {
            TextView t=new TextView(this); t.setText("Owner profile only (user 0)."); setContentView(t); return;
        }
        try {
            JSONArray a=new JSONArray(getPreferences(0).getString("devices","[]"));
            for(int i=0;i<a.length();i++) { JSONObject o=a.getJSONObject(i); inventory.put(o.getString("key"),o); }
        } catch(Exception ignored) {}
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(16),dp(20),dp(16),dp(24));
        root.setFitsSystemWindows(true); scroll.setFillViewport(true); scroll.addView(root); setContentView(scroll);
        title(root,"USB Permission Manager",26); label(root,"0.2.0-alpha.2 · Local only · Experimental");
        status=label(root,"Not connected");
        controls=column(root);
        title(controls,"1. Enable Wireless debugging",19);
        label(controls,"Open Settings alongside this app if supported. Developer options → Wireless debugging → On. Approve the network if Android asks.");
        button(controls,"Open Settings beside this app",this::openSettingsAdjacent);
        title(controls,"2. Connect / pair",19);
        label(controls,"Already paired? Tap Connect. First use: in Settings choose Pair device with pairing code, keep the dialog open and enter its six digits here. Ports are detected automatically.");
        pairCode=input(controls,"Six-digit pairing code (first use)",true);
        pairCode.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});
        pairCode.setSaveEnabled(false);
        LinearLayout advanced=column(controls);
        pairPort=input(advanced,"Optional manual pairing port",false);
        connectPort=input(advanced,"Optional manual connection port",false);
        advanced.setVisibility(View.GONE);
        button(controls,"Manual port fallback",()->advanced.setVisibility(advanced.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        button(controls,"Pair & Connect",()->{
            if(ready){toast("Already connected");return;}
            try {
                int pp=optionalPort(pairPort),cp=optionalPort(connectPort);
                String code=pairCode.getText().toString().trim();
                if(!code.matches("[0-9]{6}"))throw new IllegalArgumentException("Enter the six-digit code shown by Android");
                pairCode.setText("");
                run("Detecting local pairing service",()->{
                    if(adb==null)adb=LocalAdb.get(this);
                    int port=pp!=0?pp:LocalDiscovery.find(this,LocalDiscovery.PAIR);
                    adb.pairLocal(port,code);
                    // Pairing and connection ports are distinct; discover the current connection service after pairing.
                    try{return connectAndRead(cp);}catch(Exception e){throw new IllegalStateException("Pairing succeeded. Tap Connect (already paired). "+e.getMessage(),e);}
                },true);
            }catch(Exception e){toast(e.getMessage());}
        });
        button(controls,"Connect (already paired)",()->{
            if(ready){toast("Already connected");return;}
            try{int cp=optionalPort(connectPort);run("Detecting local connection service",()->connectAndRead(cp),true);}
            catch(Exception e){toast(e.getMessage());}
        });
        title(controls,"3. Configure USB devices",19);
        label(controls,"Select a device below, review matching apps and confirm each rule. Wireless debugging is required only while reading or changing system rules.");
        button(controls,"4. Finish & open Settings to disable debugging",()->{
            if(!ready&&adb==null){openSettingsAdjacent();return;}
            run("Disconnecting",()->{
                ready=false;if(adb!=null){adb.finishSession();adb=null;}dump="";
                return "Disconnected. Turn Wireless debugging off. To leave split screen, drag the divider towards Settings. Keep the pairing for next time.";
            },true,()->openSettingsAdjacent());
        });
        label(controls,"To finish: turn Wireless debugging off manually. Android controls split-screen exit; drag the divider to close Settings. Keep the pairing for reuse, or Forget it in Settings to revoke authorization.");
        title(root,"USB devices",21);
        button(root,"Refresh devices & rules",()->{if(ready) run("Reading system rules",()->{dump=adb.snapshot();return "System rules refreshed";},true); else refresh();});
        devices=column(root);
        selectedTitle=title(root,"Select a connected USB device",21);
        apps=column(root); refresh();
    }

    private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private LinearLayout column(LinearLayout parent){LinearLayout c=new LinearLayout(this);c.setOrientation(1);parent.addView(c,new LinearLayout.LayoutParams(-1,-2));return c;}
    private TextView label(LinearLayout p,String text){TextView t=new TextView(this);t.setText(text);t.setTextSize(14);t.setPadding(0,dp(5),0,dp(5));t.setTextIsSelectable(true);p.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;}
    private TextView title(LinearLayout p,String s,int size){TextView t=label(p,s);t.setTextSize(size);t.setTypeface(null,android.graphics.Typeface.BOLD);return t;}
    private void button(LinearLayout p,String s,Runnable fn){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setOnClickListener(v->{if(busy){toast("Operation in progress");return;}fn.run();});p.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    private EditText input(LinearLayout p,String hint,boolean secret){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setInputType(InputType.TYPE_CLASS_NUMBER|(secret?InputType.TYPE_NUMBER_VARIATION_PASSWORD:0));p.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;}
    private int optionalPort(EditText e){String s=e.getText().toString().trim();if(s.isEmpty())return 0;int p=Integer.parseInt(s);if(p<1||p>65535)throw new IllegalArgumentException("Invalid port");return p;}
    private void openSettingsAdjacent(){
        Intent i=new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
        if(Build.VERSION.SDK_INT>=32)i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        try{startActivity(i);}
        catch(Exception e){try{startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));}catch(Exception ex){toast("Open Developer options manually in Settings");}}
    }
    private String connectAndRead(int manualPort)throws Exception{
        if(adb==null)adb=LocalAdb.get(this);
        try{
            int port=manualPort!=0?manualPort:LocalDiscovery.find(this,LocalDiscovery.CONNECT);
            adb.connectLocal(port);dump=adb.snapshot();ready=true;
            return "Connected · MANAGE_USB verified. Select USB device below.";
        }catch(Exception e){ready=false;dump="";adb.finishSession();throw e;}
    }
    private void toast(String s){Toast.makeText(this,s==null?"Unknown error":s,Toast.LENGTH_LONG).show();}
    private interface Work{String go()throws Exception;}
    private void run(String name,Work op,boolean refresh){run(name,op,refresh,null);}
    private void run(String name,Work op,boolean refresh,Runnable after){
        if(busy)return;busy=true;status.setText(name+"…");
        worker.execute(()->{String msg;try{msg=op.go();}catch(Throwable e){msg="Error: "+e.getClass().getSimpleName()+": "+e.getMessage();}
            final String result=msg;
            runOnUiThread(()->{if(destroyed)return;busy=false;status.setText(result);if(refresh)refresh();if(after!=null&&!result.startsWith("Error:"))after.run();});
        });
    }
    @Override protected void onResume(){super.onResume();if(devices!=null&&!busy)refresh();}
    private List<UsbDevice> connected(){return new ArrayList<>(usb.getDeviceList().values());}
    private void refresh(){
        if(devices==null)return;
        List<UsbDevice> now=connected();
        devices.removeAllViews();Set<String> live=new HashSet<>();
        String prior=selected==null?null:selected.getDeviceName();
        selected=null;
        for(UsbDevice d:now){
            String k=UsbRules.key(d);live.add(k);
            try{JSONObject o=new JSONObject();o.put("key",k);o.put("label",UsbRules.name(d));o.put("id",UsbRules.id(d));o.put("lastSeen",System.currentTimeMillis());inventory.put(k,o);}catch(Exception ignored){}
            if(d.getDeviceName().equals(prior))selected=d;
            button(devices,UsbRules.name(d)+"  "+UsbRules.id(d)+" · Connected",()->{selected=d;showApps();});
        }
        if(now.isEmpty())label(devices,"No USB host devices connected.");
        for(JSONObject o:inventory.values())if(!live.contains(o.optString("key")))label(devices,o.optString("label")+"  "+o.optString("id")+" · Disconnected (inventory only)");
        getPreferences(0).edit().putString("devices",new JSONArray(inventory.values()).toString()).apply();
        if(selected==null&&now.size()==1)selected=now.get(0);
        showApps();
    }
    private List<ApplicationInfo> installed(){List<ApplicationInfo> result=new ArrayList<>();for(ApplicationInfo a:getPackageManager().getInstalledApplications(0))if(a.uid>=10000&&a.uid<100000&&!a.packageName.equals(getPackageName()))result.add(a);result.sort(Comparator.comparing(a->a.loadLabel(getPackageManager()).toString().toLowerCase(Locale.ROOT)));return result;}
    private void showApps(){
        apps.removeAllViews();if(selected==null){selectedTitle.setText("Select a connected USB device");return;}
        UsbDevice d=selected;selectedTitle.setText(UsbRules.name(d)+" · "+UsbRules.id(d));
        label(apps,"Device filter: "+UsbRules.key(d)+". Identical devices may share rules. Connect to read system state.");
        List<ApplicationInfo> all=installed();
        Map<String,String> handlers=UsbRules.handlers(getPackageManager(),d);
        Map<String,String> observed=UsbRules.observed(dump,d,all);
        Set<String> candidates=new HashSet<>(handlers.keySet());candidates.addAll(observed.keySet());candidates.addAll(manual.keySet());
        button(apps,"Add application manually",()->{
            String[] labels=new String[all.size()];
            for(int i=0;i<all.size();i++)labels[i]=all.get(i).loadLabel(getPackageManager())+"\n"+all.get(i).packageName;
            new AlertDialog.Builder(this).setTitle("Installed applications").setItems(labels,(dlg,i)->{manual.put(all.get(i).packageName,"Manual selection");showApps();}).setNegativeButton("Cancel",null).show();
        });
        if(candidates.isEmpty())label(apps,"No USB handler or observed rule found. Runtime-only apps can be selected manually.");
        for(ApplicationInfo a:all)if(candidates.contains(a.packageName)){
            title(apps,a.loadLabel(getPackageManager()).toString(),17);
            label(apps,a.packageName+" · UID "+a.uid+"\n"+handlers.getOrDefault(a.packageName,manual.getOrDefault(a.packageName,"Observed USB state"))+
                "\n"+observed.getOrDefault(a.packageName,"No matching observed rule / state unknown"));
            button(apps,"Manage access & handler",()->manage(d,a,observed.get(a.packageName)));
        }
        button(apps,"View raw USB system state",()->{
            ScrollView s=new ScrollView(this);TextView t=new TextView(this);t.setTextIsSelectable(true);t.setText(dump.isEmpty()?"Not read yet":dump);s.addView(t);
            new AlertDialog.Builder(this).setTitle("System dump (read only)").setView(s).setPositiveButton("Close",null).show();
        });
    }
    private void manage(UsbDevice d,ApplicationInfo a,String state){
        if(!ready){toast("Pair and connect to Wireless debugging first");return;}
        String[] labels={"Allow USB access (persistent)","Deny USB access (persistent)","Exclude from USB handler selection","Remove handler exclusion"};
        String[] ops={"grant","deny","block-launch","unblock-launch"};
        new AlertDialog.Builder(this).setTitle(a.loadLabel(getPackageManager()))
            .setItems(labels,(dialog,i)->new AlertDialog.Builder(this).setTitle("Confirm USB rule")
                .setMessage(labels[i]+"\n\n"+a.packageName+"\n"+UsbRules.name(d)+" ("+UsbRules.id(d)+")\n\nApplies to matching Android device filter. Persistent denial is not reset to prompt. Handler exclusion may not stop private runtime detection. Defaults are not changed.")
                .setNegativeButton("Cancel",null).setPositiveButton("Apply",(x,y)->{
                    List<UsbDevice> now=connected();int matches=0;boolean same=false;
                    for(UsbDevice live:now)if(UsbRules.id(live).equals(UsbRules.id(d))){matches++;if(live.getDeviceName().equals(d.getDeviceName())&&UsbRules.key(live).equals(UsbRules.key(d)))same=true;}
                    if(matches!=1||!same){toast("USB selection changed or ambiguous. Refresh and reconnect.");return;}
                    run("Applying "+ops[i],()->{
                        String response=adb.apply(ops[i],UsbRules.id(d),a.packageName,a.uid);
                        try{dump=adb.snapshot();return response+"\nSystem snapshot refreshed. Check observed rule and reconnect to verify actual behavior.";}
                        catch(Exception e){dump="";return response+"\nReadback FAILED: "+e.getMessage();}
                    },true);
                }).show()).setNegativeButton("Cancel",null).show();
    }
    @Override protected void onDestroy(){destroyed=true;worker.execute(()->{if(adb!=null)adb.finishSession();});worker.shutdown();super.onDestroy();}
}
