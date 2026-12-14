package me.rosmontis.bedtime;

public class EndpointCheck {
    public static void main(String[] args){
        String target="https://example.org/v1/chat/completions";
        for(String input:new String[]{" https://example.org/v1/ ",target,target+"/"}){
            if(!Endpoint.normalize(input).equals(target))throw new AssertionError(input);
        }
        for(String bad:new String[]{"http://example.org","https://user@example.org","https://a:65536",
                "https://host?token=abc","https://host/#test","ftp://example.org","/v1","https://"}){
            try{Endpoint.normalize(bad);throw new AssertionError(bad);}
            catch(IllegalArgumentException expected){}
        }
        if(Endpoint.namespace(target,"a").equals(Endpoint.namespace(target,"b")))throw new AssertionError("model collision");
        if(Endpoint.namespace(target,"a").equals(Endpoint.namespace(Endpoint.DEFAULT,"a")))throw new AssertionError("host collision");
        System.out.println("PASS: URL normalization, rejection cases and cache isolation");
    }
}
