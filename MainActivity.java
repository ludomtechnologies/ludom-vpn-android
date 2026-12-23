package com.ludom.vpn;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;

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
    Account account;
    List<String> names;
    static volatile long since;
    Screens screen;
    final Runnable tick=new Runnable(){
        public void run(){
            if(screen.lastUp!=(active!=null)){screen.render();status.setText("");if(active==null&&!screen.signedIn)screen.showLogin("");}
            else screen.clock();
            if(active!=null&&!busy&&!sampling&&screen.page==1)sampleTraffic();
            screen.root.postDelayed(this,1000);
        }
    };
    private boolean sampling;
    private void sampleTraffic(){
        sampling=true;
        long session=since;
        worker.execute(()->{
            try{
                var stats=backend.getStatistics(tunnel);
                if(stats==null||stats.peers().length==0)throw new IOException();
                long time=SystemClock.elapsedRealtime(),rx=stats.totalRx(),tx=stats.totalTx();
                runOnUiThread(()->{
                    sampling=false;
                    if(active!=null&&session==since&&!isDestroyed())screen.traffic(session,time,rx,tx);
                });
            }catch(Exception unavailable){
                runOnUiThread(()->{
                    sampling=false;
                    if(active!=null&&session==since&&!isDestroyed())screen.noSample();
                });
            }
        });
    }
    TextView status;
    LinearLayout layout;
    String pending;
    Map<String,Integer> results=new HashMap<>();
    boolean busy;
    UpdateUI updater;

    public void onCreate(Bundle state){
        super.onCreate(state);
        if(backend==null) backend=new GoBackend(getApplicationContext());
        account=new Account(getApplicationContext());
        screen=new Screens(this);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            ()->{if(screen.page!=1)screen.open(1);else moveTaskToBack(true);});
        refresh(null);
        if(state!=null)pending=state.getString("pending");
        if(account.saved()){
            screen.restoring();
            load(null,null);
        }
    }
    protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putString("pending",pending);
    }
    protected void onResume(){super.onResume();screen.render();screen.root.post(tick);}
    protected void onPause(){screen.root.removeCallbacks(tick);super.onPause();}
    void refresh(String select){
        names=new ArrayList<>(account.servers.keySet()); Collections.sort(names);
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
    void signOut(){
        if(!ready())return;
        busy=true;status.setText("Signing out...");
        worker.execute(()->{account.logout();runOnUiThread(()->{
            busy=false;results.clear();refresh(null);screen.showLogin("");status.setText("");
        });});
    }
    void sync(){
        if(!ready())return;
        if(!screen.signedIn){screen.showLogin("");return;}
        load(null,null);
    }
    void load(String user,String password){
        busy=true;status.setText("Loading servers...");
        worker.execute(()->{
            try{
                if(user==null&&account.token==null)account.restore();
                account.load(user,password);
                runOnUiThread(()->{
                    busy=false;results.clear();refresh(null);
                    if(!screen.signedIn)screen.showAccount();else screen.open(2);
                    status.setText(names.isEmpty()?"No enabled servers. Contact your admin.":"");
                });
            }catch(Exception e){failed(e);}
        });
    }
    void failed(Exception e){
        runOnUiThread(()->{
            busy=false;
            String message=e instanceof Account.Failure?e.getMessage():"Could not connect. Check your network and try again.";
            if(account.token==null){
                refresh(null);
                if(active==null)screen.showLogin(message);
                else status.setText("Disconnect to sign in again.");
            }else{
                if(!screen.signedIn)screen.showAccount();
                status.setText(message);
            }
        });
    }
    protected void onActivityResult(int id,int code,Intent data){
        super.onActivityResult(id,code,data);
        if(id==3){updater.permissionResult();return;}
        if(id==2){if(code==RESULT_OK && pending!=null && names.contains(pending)) change(pending); else status.setText(code==RESULT_OK?"Sign in and retry.":"VPN permission declined.");pending=null;return;}
    }
    void test(boolean auto){
        if(!ready())return;
        busy=true; status.setText("Testing "+names.size()+" servers...");
        worker.execute(()->{
            List<Future<Integer>> jobs=new ArrayList<>();
            for(String name:names) jobs.add(probes.submit(()->Latency.measure(account.host(name))));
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
                    backend.setState(tunnel,Tunnel.State.UP,account.enroll(getApplicationContext(),name));
                    since=SystemClock.elapsedRealtime();active=name;
                }
                runOnUiThread(()->{busy=false; screen.render();screen.open(1);status.setText("");if(!screen.signedIn)screen.showLogin("");});
            }catch(Exception e){failed(e);}
        });
    }
}
