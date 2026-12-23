package com.ludom.vpn;
import java.net.InetAddress;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.*;

class Latency {
    static int parse(String output) {
        Matcher m=Pattern.compile("time[=<]([0-9.]+)\\s*ms").matcher(output);
        List<Double> values=new ArrayList<>();
        while(m.find()) values.add(Double.parseDouble(m.group(1)));
        Collections.sort(values);
        if(values.size()<2) return -1;
        return (int)Math.round(values.size()==2 ? (values.get(0)+values.get(1))/2 : values.get(1));
    }
    static int measure(String host) {
        try {
            InetAddress ip=InetAddress.getByName(host);
            String cmd=ip.getAddress().length==4?"/system/bin/ping":"/system/bin/ping6";
            Process p=new ProcessBuilder(cmd,"-n","-c","3","-W","1",ip.getHostAddress()).start();
            if(!p.waitFor(5,TimeUnit.SECONDS)){p.destroyForcibly(); return -1;}
            try(var stream=p.getInputStream()){return parse(new String(stream.readAllBytes()));}
        } catch(Exception e){return -1;}
    }
    static int best(int[] times){
        int winner=-1;
        for(int i=0;i<times.length;i++)
            if(times[i]>=0 && (winner<0 || times[i]<times[winner])) winner=i;
        return winner;
    }
}
