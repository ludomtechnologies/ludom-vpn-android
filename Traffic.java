package com.ludom.vpn;

import java.util.Locale;

final class Traffic {
    long received,sent;
    double down,up;
    private long last=-1;

    void sample(long millis,long rx,long tx){
        long elapsed=millis-last;
        boolean valid=last>=0 && elapsed>0 && elapsed<=3500;
        down=valid?Math.max(0,rx-received)*1000.0/elapsed:0;
        up=valid?Math.max(0,tx-sent)*1000.0/elapsed:0;
        last=millis;received=rx;sent=tx;
    }

    static String size(double bytes){
        String[] units={"B","KB","MB","GB","TB"};
        int i=0;
        while(bytes>=1000 && i<units.length-1){bytes/=1000;i++;}
        return String.format(Locale.ROOT,i==0||bytes>=100?"%.0f %s":"%.1f %s",bytes,units[i]);
    }
}
