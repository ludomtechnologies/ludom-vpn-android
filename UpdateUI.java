package com.ludom.vpn;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;
import java.io.File;
import java.util.Arrays;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

final class UpdateUI {
    private static final ExecutorService queue=Executors.newSingleThreadExecutor();
    private static boolean started;
    private final MainActivity owner;
    private final Button button;
    private final PackageInfo installed;
    private Updates pending;

    UpdateUI(MainActivity activity){
        owner=activity;
        try {
            installed=owner.getPackageManager().getPackageInfo(owner.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        } catch(PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
        button=new Button(owner);
        button.setAllCaps(false);
        button.setTextColor(Screens.ACCENT);
        var surface=new android.graphics.drawable.GradientDrawable();
        surface.setColor(0xff18191e);
        surface.setCornerRadius(12*owner.getResources().getDisplayMetrics().density);
        button.setBackground(surface);
        reset();
        button.setOnClickListener(v->check(true));
        int margin=Math.round(12*owner.getResources().getDisplayMetrics().density);
        var params=new android.widget.LinearLayout.LayoutParams(-1,-2);
        params.topMargin=margin;
        owner.layout.addView(button,params);
        if(!started){started=true;check(false);}
    }

    void reset(){
        button.setEnabled(true);
        button.setText("Check for updates  ·  "+installed.versionName);
    }
    boolean closed(){return owner.isFinishing()||owner.isDestroyed();}
    void message(String text){Toast.makeText(owner,text,Toast.LENGTH_LONG).show();}
    void check(boolean manual){
        if(owner.busy)return;
        button.setEnabled(false);
        button.setText("Checking for updates…");
        queue.execute(()->{
            try{
                Updates next=Updates.check();
                owner.runOnUiThread(()->{
                    if(closed())return;
                    reset();
                    if(next.build<=installed.getLongVersionCode()){
                        if(manual)message("Ludom VPN is up to date.");
                        return;
                    }
                    button.setText("Update available  ·  "+next.tag);
                    if(owner.busy||!owner.hasWindowFocus()&&!manual)return;
                    new AlertDialog.Builder(owner).setTitle("Update Ludom VPN")
                        .setMessage("Download and install "+next.tag+"? Android will ask you to confirm.")
                        .setNegativeButton("Later",null).setPositiveButton("Update",(d,i)->prepare(next)).show();
                });
            }catch(Exception e){
                owner.runOnUiThread(()->{if(!closed()){reset();if(manual)message("Could not verify updates. Try again later.");}});
            }
        });
    }

    void prepare(Updates next){
        if(!owner.ready())return;
        if(!owner.getPackageManager().canRequestPackageInstalls()){
            pending=next;
            try{
                owner.startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+owner.getPackageName())),3);
            }catch(RuntimeException e){pending=null;message("Allow installation from Ludom VPN in Android settings.");}
        }else download(next);
    }

    void permissionResult(){
        Updates next=pending;
        pending=null;
        if(next!=null&&owner.getPackageManager().canRequestPackageInstalls())download(next);
        else message("Update postponed. Check for updates when ready.");
    }

    void download(Updates next){
        owner.busy=true;
        button.setEnabled(false);
        button.setText("Downloading and verifying…");
        queue.execute(()->{
            File temp=null;
            try{
                temp=File.createTempFile("update-",".apk",owner.getCacheDir());
                next.download(temp);
                PackageInfo candidate=owner.getPackageManager().getPackageArchiveInfo(temp.getPath(),PackageManager.GET_SIGNING_CERTIFICATES);
                if(candidate==null || !owner.getPackageName().equals(candidate.packageName)
                   ||candidate.getLongVersionCode()!=next.build || next.build<=installed.getLongVersionCode()
                   ||candidate.signingInfo==null || !Arrays.equals(installed.signingInfo.getApkContentsSigners(),
                       candidate.signingInfo.getApkContentsSigners()))throw new SecurityException();
                if(!temp.renameTo(UpdateProvider.apk(owner)))throw new java.io.IOException();
                owner.runOnUiThread(()->{
                    owner.busy=false;
                    if(closed())return;
                    reset();
                    if(!owner.ready())return;
                    try{
                        owner.startActivity(new Intent(Intent.ACTION_VIEW)
                          .setDataAndType(UpdateProvider.URI,UpdateProvider.MIME)
                          .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    }catch(RuntimeException e){message("Android could not start the package installer.");}
                });
            }catch(Exception e){
                owner.runOnUiThread(()->{
                    owner.busy=false;
                    if(!closed()){reset();message("Update failed. Check your connection and signing certificate.");}
                });
            }finally{if(temp!=null)temp.delete();}
        });
    }
}
