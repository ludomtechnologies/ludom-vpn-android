package com.ludom.vpn;

import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

final class Updates {
    static final String REPO="ludomtechnologies/ludom-vpn-android";
    static final String MODULUS="sd7uelYjBx7KnuOc06FFvgWm3UvVr8+JMs95NlxarYTRO3DbQRLII3GUEmkn3WRFpKw2pQmxDWDY2/fWLac1fYNhx8ZuDtvSqYBLz4TN4q3cQE2y1cIqGyUaq9dV4CVQjXuQ2f/gEu6Lyudd5oud8BJdHgLBtEon84UWopq4+OUSOv9AGg8MvbDertMJBAoeps3BaS6hfAeOBQGvxhP6ang8BQlc0Kre/TWciSwHaEEGUgFhfj/1z8AZ9czH8rAkf5JmAE7ogl8vJ5gnicHDgHzMnzIXgdM1WJ+wH3vkz1lCk3QwF/Ahl5LESeBNSq3xz7W0UZE8OhkeG/LxNACTj/N900CZ+DfOPwHpRk3Ss2YzBAceh75u1DOmhsYWewIGWtGiIugXV/rv7O3UgE6M8C880irtiJ9bc62Xi9chwiQivjImSSPqMVBRSDFAsCSr2yHc6Kv/3wvW0Ldf229LuZ9y6q0+n3XXWVO/ENvtuRXIG+cE9eV6T2psn5ll55bF";
    final int build;
    final String tag,hash;

    Updates(String manifest) throws GeneralSecurityException {
        String[] fields=manifest.trim().split(" ");
        if(fields.length!=5 || !fields[0].equals("ludom-android") ||
           !fields[1].matches("[1-9][0-9]{0,9}") ||
           !fields[2].matches("v[0-9]+\\.[0-9]+\\.[0-9]+(-preview\\.[0-9]+)?") ||
           !fields[3].matches("[0-9a-f]{64}")) throw new SignatureException("Invalid update notice");
        var key=new RSAPublicKeySpec(new BigInteger(1,Base64.getDecoder().decode(MODULUS)),BigInteger.valueOf(65537));
        Signature signature=Signature.getInstance("SHA256withRSA");
        signature.initVerify(KeyFactory.getInstance("RSA").generatePublic(key));
        signature.update(String.join(" ",fields[0],fields[1],fields[2],fields[3]).getBytes(StandardCharsets.US_ASCII));
        if(!signature.verify(Base64.getDecoder().decode(fields[4]))) throw new SignatureException("Invalid update signature");
        build=Integer.parseInt(fields[1]);
        tag=fields[2];
        hash=fields[3];
    }

    static void fetch(String url,OutputStream out,int limit) throws IOException {
        var c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        try {
            if(c.getResponseCode()!=200 || !"https".equals(c.getURL().getProtocol())) throw new IOException("Update unavailable");
            try(InputStream in=c.getInputStream()){
                byte[] buffer=new byte[16384];
                int n;
                while((n=in.read(buffer))!=-1){
                    limit-=n;
                    if(limit<0) throw new IOException("Download too large");
                    out.write(buffer,0,n);
                }
            }
        } finally { c.disconnect(); }
    }

    static Updates check() throws Exception {
        var out=new ByteArrayOutputStream();
        fetch("https://raw.githubusercontent.com/"+REPO+"/main/update.txt",out,4096);
        return new Updates(out.toString("US-ASCII"));
    }

    boolean matches(File file) throws Exception {
        var sha=MessageDigest.getInstance("SHA-256");
        try(var in=new FileInputStream(file)){
            byte[] block=new byte[16384];
            int n;
            while((n=in.read(block))!=-1)sha.update(block,0,n);
        }
        return hash.equals(String.format(java.util.Locale.ROOT,"%064x",new BigInteger(1,sha.digest())));
    }

    void download(File file) throws Exception {
        try(var out=new FileOutputStream(file)){
            fetch("https://github.com/"+REPO+"/releases/download/"+tag+"/LudomVPN.apk",out,64*1024*1024);
        }
        if(!matches(file))throw new SignatureException("Download verification failed");
    }
}
