package com.ludom.vpn;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.provider.OpenableColumns;
import android.widget.*;
import com.wireguard.android.backend.*;
import com.wireguard.config.Config;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static GoBackend backend;
    static volatile String active;
    static final Tunnel tunnel=new Tunnel(){
        public String getName(){return "LudomVPN";}
        public void onStateChange(State s){if(s==State.DOWN) active=null;}
    };
    static final ExecutorService worker=Executors.newSingleThreadExecutor(), probes=Executors.newFixedThreadPool(8);
    SharedPreferences profiles;
    List<String> names;
    static volatile long since;
    Screens screen;
    final Runnable tick=new Runnable(){
        public void run(){
            if(screen.lastUp!=(active!=null)){screen.render();status.setText("");}
            else screen.clock();
            screen.root.postDelayed(this,1000);
        }
    };
    TextView status;
    LinearLayout layout;
    String pending;
    Map<String,Integer> results=new HashMap<>();
    boolean busy;
    UpdateUI updater;

    public void onCreate(Bundle state){
        super.onCreate(state);
        if(backend==null) backend=new GoBackend(getApplicationContext());
        profiles=getSharedPreferences("profiles",MODE_PRIVATE);
        screen=new Screens(this);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            ()->{if(screen.page!=1)screen.open(1);else moveTaskToBack(true);});
        refresh(null);
        if(state!=null){pending=state.getString("pending");screen.open(state.getInt("tab",1));}
    }
    protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putString("pending",pending);b.putInt("tab",screen.page);
    }
    protected void onResume(){super.onResume();screen.render();screen.root.post(tick);}
    protected void onPause(){screen.root.removeCallbacks(tick);super.onPause();}
    Config config(String name) throws Exception {
        return Config.parse(new BufferedReader(new StringReader(profiles.getString(name,""))));
    }
    String host(Config c){return c.getPeers().get(0).getEndpoint().get().getHost();}
    void refresh(String select){
        names=new ArrayList<>(profiles.getAll().keySet()); Collections.sort(names);
        screen.refresh(select);
    }
    String selected(){
        if(screen.choice==null)status.setText("Select a server first.");
        return screen.choice;
    }
    boolean ready(){
        if(active==null)return true;
        status.setText("Disconnect "+active+" first."); return false;
    }
    void remove(){
        if(!ready())return;
        String n=selected(); if(n==null)return;
        new AlertDialog.Builder(this).setMessage("Remove "+n+" from Ludom?").setNegativeButton("Cancel",null)
            .setPositiveButton("Remove",(d,i)->{profiles.edit().remove(n).apply(); results.remove(n); refresh(null); status.setText("Profile removed.");}).show();
    }
    void pick(){
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),1);
    }
    protected void onActivityResult(int id,int code,Intent data){
        super.onActivityResult(id,code,data);
        if(id==3){updater.permissionResult();return;}
        if(id==2){if(code==RESULT_OK && pending!=null) change(pending); else status.setText("VPN permission declined.");pending=null;return;}
        if(id!=1 || code!=RESULT_OK || data==null)return;
        List<Uri> files=new ArrayList<>();
        ClipData clip=data.getClipData();
        if(clip==null)files.add(data.getData());
        else for(int i=0;i<clip.getItemCount();i++)files.add(clip.getItemAt(i).getUri());
        busy=true; status.setText("Importing...");
        worker.execute(()->{
            int count=0;
            for(Uri uri:files){
                try(var cursor=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null);
                    var stream=getContentResolver().openInputStream(uri)){
                    cursor.moveToFirst();
                    String name=cursor.getString(0).replaceFirst("(?i)\\.conf$","").trim();
                    if(name.isEmpty() || profiles.contains(name))continue;
                    Config c=Config.parse(stream);
                    if(c.getPeers().size()!=1 || host(c).isEmpty())continue;
                    profiles.edit().putString(name,c.toWgQuickString()).apply(); count++;
                }catch(Exception ignored){}
            }
            String msg=count+" imported. "+(files.size()-count)+" duplicate, invalid or unreadable.";
            runOnUiThread(()->{busy=false; refresh(null);screen.open(2);status.setText(msg);});
        });
    }
    void test(boolean auto){
        if(!ready())return;
        busy=true; status.setText("Testing "+names.size()+" servers...");
        worker.execute(()->{
            List<Future<Integer>> jobs=new ArrayList<>();
            for(String name:names) jobs.add(probes.submit(()->Latency.measure(host(config(name)))));
            int[] times=new int[names.size()];
            for(int i=0;i<times.length;i++){
                try{times[i]=jobs.get(i).get();}catch(Exception e){times[i]=-1;}
            }
            runOnUiThread(()->{
                busy=false;
                if(isDestroyed() || isFinishing())return;
                for(int i=0;i<times.length;i++)results.put(names.get(i),times[i]);
                int best=Latency.best(times);
                String n=best<0?null:names.get(best); refresh(n);
                status.setText(n==null?"No reliable results. Select manually.":"Best ping: "+n+" ("+times[best]+" ms)");
                if(auto && n!=null)connect(n);
            });
        });
    }
    void connect(String name){
        if(!ready())return;
        Intent permission=VpnService.prepare(this);
        if(permission==null)change(name);
        else {pending=name; startActivityForResult(permission,2);}
    }
    void change(String name){
        busy=true; status.setText(name==null?"Disconnecting...":"Starting "+name+"...");
        worker.execute(()->{
            try{
                if(name==null) backend.setState(tunnel,Tunnel.State.DOWN,null);
                else {
                    backend.setState(tunnel,Tunnel.State.UP,config(name));
                    since=SystemClock.elapsedRealtime();active=name;
                }
                runOnUiThread(()->{busy=false; screen.render();screen.open(1);status.setText("");});
            }catch(Exception e){runOnUiThread(()->{busy=false; status.setText("Tunnel operation failed. Check profile and VPN permission.");});}
        });
    }
}
