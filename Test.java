package com.ludom.vpn;
class Test {
    public static void main(String[] args){
        assert Latency.parse("time=21.5 ms\ntime=991 ms\ntime=13 ms")==22;
        assert Latency.parse("time=10 ms\ntime=20 ms")==15;
        assert Latency.parse("time=13 ms")==-1;
        assert Latency.best(new int[]{-1,25,15,15})==2;
        assert Latency.best(new int[]{-1,-1})==-1;
        System.out.println("Latency tests passed");
    }
}
