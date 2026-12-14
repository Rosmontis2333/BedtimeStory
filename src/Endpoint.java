package me.rosmontis.bedtime;

import java.net.URI;
import java.util.UUID;
import java.nio.charset.StandardCharsets;

final class Endpoint {
    static final String DEFAULT="https://api.deepseek.com/chat/completions";
    static final String MODEL="deepseek-flash";
    static String normalize(String input){
        URI uri=URI.create(input.trim());
        if(!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null ||
            uri.getRawUserInfo()!=null || uri.getRawQuery()!=null || uri.getRawFragment()!=null ||
            uri.getPort()>65535 || uri.getPort()==0 || uri.getRawAuthority().endsWith(":"))
            throw new IllegalArgumentException("Invalid endpoint");
        String value=uri.normalize().toASCIIString().replaceFirst("/+$","");
        return value.endsWith("/chat/completions")?value:value+"/chat/completions";
    }
    static String namespace(String url,String model){
        if(DEFAULT.equals(url)&&MODEL.equals(model))return "";
        return UUID.nameUUIDFromBytes((url+"\n"+model).getBytes(StandardCharsets.UTF_8))+"-";
    }
}
