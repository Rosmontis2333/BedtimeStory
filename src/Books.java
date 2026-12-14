package me.rosmontis.bedtime;

import android.text.Html;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.nio.charset.Charset;
import java.util.*;
import java.util.zip.*;
import java.net.URI;
import java.nio.file.Files;

final class Books {
    static byte[] read(InputStream input, int limit) throws IOException {
        try (InputStream stream = input; ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[32768];
            int count;
            while ((count = stream.read(buffer)) != -1) {
                if (bytes.size() + count > limit) throw new IOException("内容超过限制");
                bytes.write(buffer, 0, count);
            }
            return bytes.toByteArray();
        }
    }

    static String text(File file) throws Exception {
        try (InputStream source = new FileInputStream(file)) {
            if (source.read() == 80 && source.read() == 75) return epub(file);
        }
        byte[] bytes = read(new FileInputStream(file), 24 << 20);
        String utf = new String(bytes, "UTF-8");
        if (utf.startsWith("\ufffd\ufffd")) {
            if (bytes[0] == -1 || bytes[0] == -2) return new String(bytes, "UTF-16");
        }
        return utf.contains("\ufffd") ? new String(bytes, Charset.forName("GB18030")) : utf;
    }

    private static byte[] entry(ZipFile zip, String name) throws IOException {
        ZipEntry item = zip.getEntry(name);
        if (item == null) throw new IOException("EPUB 缺少 " + name);
        return read(zip.getInputStream(item), 6 << 20);
    }

    private static XmlPullParser parse(byte[] bytes) throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(new ByteArrayInputStream(bytes), null);
        return parser;
    }

    private static String epub(File file) throws Exception {
        try (ZipFile zip = new ZipFile(file)) {
            XmlPullParser xml = parse(entry(zip, "META-INF/container.xml"));
            String path = null;
            while (xml.next() != 1) {
                if (xml.getEventType() == 2 && "rootfile".equals(xml.getName())) {
                    path = xml.getAttributeValue(null, "full-path");
                    break;
                }
            }
            if (path == null) throw new IOException("EPUB 目录异常");
            xml = parse(entry(zip, path));
            Map<String,String> links = new HashMap<>();
            List<String> order = new ArrayList<>();
            while (xml.next() != 1) {
                if (xml.getEventType() != 2) continue;
                if ("item".equals(xml.getName())) links.put(xml.getAttributeValue(null,"id"), xml.getAttributeValue(null,"href"));
                if ("itemref".equals(xml.getName())) order.add(xml.getAttributeValue(null,"idref"));
            }
            StringBuilder result = new StringBuilder();
            for (String key : order) {
                String address = new URI(null,null,path,null).resolve(links.get(key).replace(" ","%20")).getPath();
                String html = new String(entry(zip,address),"UTF-8").replaceAll("(?is)<(head|script|style)\\b[^>]*>.*?</\\1>", "");
                result.append(Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT)).append('\n');
                if (result.length() > 12000000) throw new IOException("请分卷导入");
            }
            return result.toString();
        }
    }

    static List<String> split(String text) {
        ArrayList<String> lines = new ArrayList<>();
        for (String block : text.replace("\ufeff","").split("[\\r\\n]+")) {
            String part = block.trim();
            int start = 0;
            for (int index = 0; index < part.length(); index++) {
                char current = part.charAt(index);
                if (Character.isHighSurrogate(current)) continue;
                if ("。！？!?".indexOf(current) >= 0 || index-start >= 89 ||
                        (index-start > 52 && "，；、：".indexOf(current) >= 0)) {
                    while (index+1 < part.length() && "”’」』！？".indexOf(part.charAt(index+1)) >= 0) index++;
                    lines.add(part.substring(start,index+1));
                    start = index+1;
                }
            }
            if (start < part.length()) lines.add(part.substring(start));
        }
        return lines;
    }

    static boolean chapter(String line) {
        return line.length()<64 && line.matches("^[ 　]*(第.{1,12}[章节卷回幕话部]|序章|序言|尾声|后记|番外|(?i:chapter)\\s+\\d+).*");
    }
}
