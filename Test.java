package com.ludom.vpn;
import java.nio.file.*;
class Test {
    public static void main(String[] args) throws Exception {
        String notice=Files.readString(Path.of("update.txt"));
        Updates release=new Updates(notice);
        if(java.util.Arrays.asList(args).contains("--release"))assert release.matches(Path.of("LudomVPN.apk").toFile());
        String xml=Files.readString(Path.of("AndroidManifest.xml"));
        assert xml.contains("versionCode=\""+release.build+"\"");
        assert xml.contains("versionName=\""+release.tag.substring(1)+"\"");
        assert !release.matches(Path.of("Test.java").toFile());
        try{
            new Updates(notice.replace(" "+release.build+" "," 9999999 "));
            throw new AssertionError("Tampered manifest accepted");
        }catch(java.security.SignatureException expected){}
        if(args.length>0 && args[0].equals("--live")){
            Updates current=Updates.check();
            assert current.tag.equals(release.tag);
            var file=Files.createTempFile("ludom-",".apk");
            try{current.download(file.toFile());}finally{Files.deleteIfExists(file);}
        }
        System.out.println("Updater tests passed");
        assert Latency.parse("time=21.5 ms\ntime=991 ms\ntime=13 ms")==22;
        assert Latency.parse("time=10 ms\ntime=20 ms")==15;
        assert Latency.parse("time=13 ms")==-1;
        assert Latency.best(new int[]{-1,25,15,15})==2;
        assert Latency.best(new int[]{-1,-1})==-1;
        System.out.println("Latency tests passed");
    }
}
